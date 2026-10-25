package com.scaler.ecom.product;

import com.scaler.ecom.product.config.CacheConfig;
import com.scaler.ecom.product.dto.PageResponse;
import com.scaler.ecom.product.dto.ProductResponse;
import com.scaler.ecom.product.repository.ProductRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Real MySQL (Flyway schema + 10k seed, FULLTEXT) and real Redis cache. Needs Docker. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class ProductServiceApplicationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Autowired TestRestTemplate rest;
    @Autowired CacheManager cacheManager;
    @Autowired ProductRepository productRepository;

    @Value("${app.jwt.secret}") String secret;
    @Value("${app.jwt.issuer}") String issuer;

    @Test
    void seedDataIsLoaded() {
        assertThat(productRepository.count()).isGreaterThanOrEqualTo(10_000);
    }

    @Test
    void productDetailIsCachedInRedisAndEvictedOnUpdate() {
        assertThat(cacheManager.getCache(CacheConfig.PRODUCTS).get(42L)).isNull();

        ResponseEntity<ProductResponse> first = rest.getForEntity("/api/v1/products/42", ProductResponse.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cacheManager.getCache(CacheConfig.PRODUCTS).get(42L)).isNotNull();

        ProductResponse p = first.getBody();
        Map<String, Object> body = Map.of("sku", p.sku(), "name", "Renamed " + p.name(), "price", p.price(),
                "stockQuantity", p.stockQuantity(), "categoryId", p.categoryId());
        ResponseEntity<ProductResponse> updated = rest.exchange("/api/v1/products/42", HttpMethod.PUT,
                new HttpEntity<>(body, bearer("ADMIN")), ProductResponse.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cacheManager.getCache(CacheConfig.PRODUCTS).get(42L)).isNull();

        ProductResponse fresh = rest.getForObject("/api/v1/products/42", ProductResponse.class);
        assertThat(fresh.name()).startsWith("Renamed ");
    }

    @Test
    void fullTextSearchFindsSeededProducts() {
        ResponseEntity<PageResponse<ProductResponse>> r = rest.exchange("/api/v1/products/search?q=headphones&size=5",
                HttpMethod.GET, null, new ParameterizedTypeReference<>() { });
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(r.getBody().totalElements()).isGreaterThan(1000);
        assertThat(r.getBody().content()).hasSize(5)
                .allSatisfy(prod -> assertThat(prod.name()).containsIgnoringCase("headphones"));
    }

    @Test
    void writesNeedAdmin() {
        Map<String, Object> body = Map.of("sku", "IT-1", "name", "IT product", "price", 10,
                "stockQuantity", 1, "categoryId", 1);
        assertThat(rest.postForEntity("/api/v1/products", body, String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(rest.exchange("/api/v1/products", HttpMethod.POST, new HttpEntity<>(body, bearer("CUSTOMER")),
                String.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(rest.exchange("/api/v1/products", HttpMethod.POST, new HttpEntity<>(body, bearer("ADMIN")),
                String.class).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    /** Mints a token exactly like user-service does (same secret + issuer). */
    private HttpHeaders bearer(String role) {
        Instant now = Instant.now();
        String token = Jwts.builder().issuer(issuer).subject("1").claim("email", "it@example.com").claim("role", role)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plus(10, ChronoUnit.MINUTES)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }
}
