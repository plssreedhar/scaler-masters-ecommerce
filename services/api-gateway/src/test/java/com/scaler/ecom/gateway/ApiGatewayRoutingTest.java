package com.scaler.ecom.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Starts four tiny fake backends (one per service) that answer with their own name, then checks the gateway
 * sends each path prefix to the right one and adds X-Request-Id. No Docker needed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ApiGatewayRoutingTest {

    static final HttpServer USER = fake("user-service");
    static final HttpServer PRODUCT = fake("product-service");
    static final HttpServer ORDER = fake("order-service");
    static final HttpServer PAYMENT = fake("payment-service");

    static HttpServer fake(String name) {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.createContext("/", ex -> {
                String reqId = ex.getRequestHeaders().getFirst("X-Request-Id");
                String auth = ex.getRequestHeaders().getFirst("Authorization");
                byte[] body = ("{\"service\":\"" + name + "\",\"path\":\"" + ex.getRequestURI().getPath()
                        + "\",\"requestId\":\"" + reqId + "\",\"auth\":\"" + auth + "\"}")
                        .getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, body.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(body);
                }
            });
            s.start();
            return s;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void backends(DynamicPropertyRegistry r) {
        r.add("app.routes.user-service", () -> "http://localhost:" + USER.getAddress().getPort());
        r.add("app.routes.product-service", () -> "http://localhost:" + PRODUCT.getAddress().getPort());
        r.add("app.routes.order-service", () -> "http://localhost:" + ORDER.getAddress().getPort());
        r.add("app.routes.payment-service", () -> "http://localhost:" + PAYMENT.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        USER.stop(0);
        PRODUCT.stop(0);
        ORDER.stop(0);
        PAYMENT.stop(0);
    }

    @Autowired WebTestClient web;

    private void expectRoutedTo(String path, String service) {
        web.get().uri(path).exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Request-Id")
                .expectBody()
                .jsonPath("$.service").isEqualTo(service)
                .jsonPath("$.path").isEqualTo(path);
    }

    @Test
    void routesEachPrefixToItsService() {
        expectRoutedTo("/api/v1/auth/login", "user-service");
        expectRoutedTo("/api/v1/users/me", "user-service");
        expectRoutedTo("/api/v1/products/42", "product-service");
        expectRoutedTo("/api/v1/categories", "product-service");
        expectRoutedTo("/api/v1/cart", "order-service");
        expectRoutedTo("/api/v1/orders/7", "order-service");
        expectRoutedTo("/api/v1/payments/orders/7", "payment-service");
    }

    @Test
    void forwardsAuthorizationAndClientRequestId() {
        web.get().uri("/api/v1/orders").header("Authorization", "Bearer abc").header("X-Request-Id", "req-123")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Request-Id", "req-123")
                .expectBody()
                .jsonPath("$.requestId").isEqualTo("req-123")
                .jsonPath("$.auth").isEqualTo("Bearer abc");
    }

    @Test
    void unknownPathIs404() {
        web.get().uri("/api/v1/unknown").exchange().expectStatus().isNotFound();
    }
}
