package com.scaler.ecom.user;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.user.dto.AddressResponse;
import com.scaler.ecom.user.dto.AuthResponse;
import com.scaler.ecom.user.dto.UserResponse;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** End-to-end flows against real MySQL + Kafka (Testcontainers). Needs Docker. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class UserServiceApplicationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @Autowired TestRestTemplate rest;
    @Autowired ObjectMapper objectMapper;

    @Test
    void registerLoginAndFetchProfile() {
        ResponseEntity<UserResponse> registered = register("dave@example.com", "Secret123");
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String token = login("dave@example.com", "Secret123").getBody().accessToken();
        ResponseEntity<UserResponse> me = rest.exchange("/api/v1/users/me", HttpMethod.GET,
                new HttpEntity<>(bearer(token)), UserResponse.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().email()).isEqualTo("dave@example.com");

        ConsumerRecord<String, String> record = consumeFirst("user.registered", "dave@example.com");
        assertThat(record.key()).isEqualTo(String.valueOf(registered.getBody().id()));
        assertThat(record.value()).contains("\"email\":\"dave@example.com\"").contains("\"eventId\"");
    }

    @Test
    void addressBookAndPasswordResetFlow() throws Exception {
        register("erin@example.com", "Secret123");
        String token = login("erin@example.com", "Secret123").getBody().accessToken();

        // first address becomes default automatically
        ResponseEntity<AddressResponse> addr = rest.exchange("/api/v1/users/me/addresses", HttpMethod.POST,
                new HttpEntity<>(Map.of("label", "Home", "recipientName", "Erin", "phone", "9876543210",
                        "line1", "1 Main St", "city", "Kakinada", "state", "AP", "postalCode", "533001",
                        "country", "India"), bearer(token)), AddressResponse.class);
        assertThat(addr.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(addr.getBody().defaultAddress()).isTrue();

        // forgot password → token arrives on Kafka → confirm → old password no longer works
        ResponseEntity<Void> resetReq = rest.postForEntity("/api/v1/auth/password-reset/request",
                Map.of("email", "erin@example.com"), Void.class);
        assertThat(resetReq.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);

        JsonNode event = objectMapper.readTree(consumeFirst("user.password-reset-requested", "erin@example.com").value());
        assertThat(event.get("email").asText()).isEqualTo("erin@example.com");
        String resetToken = event.get("resetToken").asText();

        ResponseEntity<Void> confirm = rest.postForEntity("/api/v1/auth/password-reset/confirm",
                Map.of("token", resetToken, "newPassword", "Changed123"), Void.class);
        assertThat(confirm.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(login("erin@example.com", "Secret123").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(login("erin@example.com", "Changed123").getStatusCode()).isEqualTo(HttpStatus.OK);

        // token is single-use
        ResponseEntity<String> reuse = rest.postForEntity("/api/v1/auth/password-reset/confirm",
                Map.of("token", resetToken, "newPassword", "Another123"), String.class);
        assertThat(reuse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<UserResponse> register(String email, String password) {
        return rest.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", password, "fullName", "Test User"), UserResponse.class);
    }

    private ResponseEntity<AuthResponse> login(String email, String password) {
        return rest.postForEntity("/api/v1/auth/login", Map.of("email", email, "password", password), AuthResponse.class);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    /** Polls the topic from the beginning until a record mentioning {@code needle} arrives (tests share topics). */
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
            throw new AssertionError("No record containing '" + needle + "' on topic " + topic);
        }
    }
}
