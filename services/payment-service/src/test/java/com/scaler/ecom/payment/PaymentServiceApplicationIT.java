package com.scaler.ecom.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.payment.domain.PaymentStatus;
import com.scaler.ecom.payment.repository.PaymentRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Real MySQL + Kafka: the payment side of the saga, driven purely by events. Needs Docker. */
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = {"app.payment.mock.latency=PT0S", "app.payment.mock.max-amount=5000.00"})
class PaymentServiceApplicationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @Autowired KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired PaymentRepository repository;
    @Autowired ObjectMapper objectMapper;

    private void orderCreated(long orderId, double amount) {
        kafkaTemplate.send("order.created", String.valueOf(orderId), Map.of("eventId", "e-" + orderId,
                "orderId", orderId, "userId", 1, "totalAmount", amount, "currency", "INR", "paymentMethod", "UPI"));
    }

    @Test
    void chargesOnceAndPublishesCompleted() throws Exception {
        orderCreated(501L, 999.00);
        JsonNode completed = objectMapper.readTree(consumeFirst("payment.completed", "\"orderId\":501").value());
        assertThat(completed.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(completed.get("paymentId").asText()).startsWith("pay_");

        orderCreated(501L, 999.00); // redelivery
        await().pollDelay(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(repository.findAll())
                        .filteredOn(p -> p.getOrderId() == 501L).hasSize(1));
    }

    @Test
    void declinesAboveLimit() throws Exception {
        orderCreated(502L, 9999.00);
        JsonNode failed = objectMapper.readTree(consumeFirst("payment.failed", "\"orderId\":502").value());
        assertThat(failed.get("reason").asText()).contains("exceeds limit");
    }

    @Test
    void refundsWhenPaidOrderIsCancelled() throws Exception {
        orderCreated(503L, 100.00);
        consumeFirst("payment.completed", "\"orderId\":503");

        kafkaTemplate.send("order.cancelled", "503", Map.of("eventId", "c-503", "orderId", 503, "userId", 1,
                "previousStatus", "PAID", "reason", "changed mind"));
        JsonNode refunded = objectMapper.readTree(consumeFirst("payment.refunded", "\"orderId\":503").value());
        assertThat(refunded.get("status").asText()).isEqualTo("REFUNDED");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(repository.findByOrderId(503L).orElseThrow().getStatus()).isEqualTo(PaymentStatus.REFUNDED));
    }

    private static ConsumerRecord<String, String> consumeFirst(String topic, String needle) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-" + System.nanoTime(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 30_000;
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
