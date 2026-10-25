package com.scaler.ecom.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.order.client.AddressSnapshot;
import com.scaler.ecom.order.client.ProductClient;
import com.scaler.ecom.order.client.ProductSnapshot;
import com.scaler.ecom.order.client.UserClient;
import com.scaler.ecom.order.dto.CartResponse;
import com.scaler.ecom.order.dto.OrderResponse;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Real MySQL + Redis + Kafka; product-service and user-service are stubbed at the client boundary.
 * Flow: add to cart → checkout → order.created on Kafka → payment.completed from "payment-service" → order PAID.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class OrderServiceApplicationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @MockitoBean ProductClient productClient;
    @MockitoBean UserClient userClient;

    @Autowired TestRestTemplate rest;
    @Autowired KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired ObjectMapper objectMapper;

    @Value("${app.jwt.secret}") String secret;
    @Value("${app.jwt.issuer}") String issuer;

    @BeforeEach
    void stubs() {
        when(productClient.getProducts(anyCollection())).thenReturn(Map.of(
                10L, new ProductSnapshot(10L, "SKU-10", "Lamp", new BigDecimal("499.50"), 5, null)));
        when(userClient.getMyAddress(eq(7L), anyString())).thenReturn(new AddressSnapshot(7L, "Alice", "9876543210",
                "1 Main St", null, "Kakinada", "AP", "533001", "India"));
    }

    @Test
    void cartCheckoutAndPaymentSaga() throws Exception {
        HttpHeaders alice = bearer(1L, "CUSTOMER");

        ResponseEntity<CartResponse> cart = rest.exchange("/api/v1/cart/items/10", HttpMethod.PUT,
                new HttpEntity<>(Map.of("quantity", 2), alice), CartResponse.class);
        assertThat(cart.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cart.getBody().subtotal()).isEqualByComparingTo("999.00");

        HttpHeaders withKey = bearer(1L, "CUSTOMER");
        withKey.set("Idempotency-Key", "it-key-1");
        ResponseEntity<OrderResponse> placed = rest.exchange("/api/v1/orders", HttpMethod.POST,
                new HttpEntity<>(Map.of("addressId", 7, "paymentMethod", "UPI"), withKey), OrderResponse.class);
        assertThat(placed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long orderId = placed.getBody().id();
        assertThat(placed.getBody().totalAmount()).isEqualByComparingTo("999.00");

        // retry with the same key → same order, no duplicate
        ResponseEntity<OrderResponse> replay = rest.exchange("/api/v1/orders", HttpMethod.POST,
                new HttpEntity<>(Map.of("addressId", 7, "paymentMethod", "UPI"), withKey), OrderResponse.class);
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replay.getBody().id()).isEqualTo(orderId);

        // cart cleared after commit
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(
                rest.exchange("/api/v1/cart", HttpMethod.GET, new HttpEntity<>(alice), CartResponse.class)
                        .getBody().items()).isEmpty());

        // order.created published
        JsonNode created = objectMapper.readTree(consumeFirst("order.created", "\"orderId\":" + orderId).value());
        assertThat(created.get("paymentMethod").asText()).isEqualTo("UPI");

        // payment-service reports success → order becomes PAID
        kafkaTemplate.send("payment.completed", orderId.toString(), Map.of("eventId", "e-1", "orderId", orderId,
                "paymentId", "pay_it_1", "status", "COMPLETED", "amount", 999.00));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            OrderResponse o = rest.exchange("/api/v1/orders/" + orderId, HttpMethod.GET, new HttpEntity<>(alice),
                    OrderResponse.class).getBody();
            assertThat(o.status().name()).isEqualTo("PAID");
            assertThat(o.paymentReference()).isEqualTo("pay_it_1");
            assertThat(o.tracking()).hasSize(2);
        });

        // another customer can't see it
        assertThat(rest.exchange("/api/v1/orders/" + orderId, HttpMethod.GET, new HttpEntity<>(bearer(2L, "CUSTOMER")),
                String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // admin ships it
        ResponseEntity<OrderResponse> shipped = rest.exchange("/api/v1/orders/" + orderId + "/status",
                HttpMethod.PATCH, new HttpEntity<>(Map.of("status", "SHIPPED"), bearer(9L, "ADMIN")),
                OrderResponse.class);
        assertThat(shipped.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(shipped.getBody().status().name()).isEqualTo("SHIPPED");
    }

    @Test
    void checkoutWithEmptyCartIs400() {
        ResponseEntity<String> r = rest.exchange("/api/v1/orders", HttpMethod.POST,
                new HttpEntity<>(Map.of("addressId", 7, "paymentMethod", "UPI"), bearer(5L, "CUSTOMER")), String.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private HttpHeaders bearer(Long userId, String role) {
        Instant now = Instant.now();
        String token = Jwts.builder().issuer(issuer).subject(userId.toString()).claim("email", "u" + userId + "@x.io")
                .claim("role", role).issuedAt(Date.from(now)).expiration(Date.from(now.plus(10, ChronoUnit.MINUTES)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    private static ConsumerRecord<String, String> consumeFirst(String topic, String needle) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-" + System.nanoTime(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 20_000;
            while (System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                    if (r.value() != null && r.value().contains(needle)) {
                        return r;
                    }
                }
            }
            throw new AssertionError("No record containing '" + needle + "' on " + topic);
        }
    }
}
