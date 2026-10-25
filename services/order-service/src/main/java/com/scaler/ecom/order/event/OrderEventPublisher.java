package com.scaler.ecom.order.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Publishes order events to Kafka only after the DB commit (same pattern as user-service; outbox is the upgrade). */
@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final KafkaTemplate<String, Object> kafka;
    private final String orderCreatedTopic;
    private final String orderCancelledTopic;

    public OrderEventPublisher(KafkaTemplate<String, Object> kafka,
                               @Value("${app.kafka.topics.order-created}") String orderCreatedTopic,
                               @Value("${app.kafka.topics.order-cancelled}") String orderCancelledTopic) {
        this.kafka = kafka;
        this.orderCreatedTopic = orderCreatedTopic;
        this.orderCancelledTopic = orderCancelledTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OrderCreatedEvent e) {
        send(orderCreatedTopic, e.orderId(), e.eventId(), e);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OrderCancelledEvent e) {
        send(orderCancelledTopic, e.orderId(), e.eventId(), e);
    }

    private void send(String topic, Long orderId, String eventId, Object payload) {
        kafka.send(topic, String.valueOf(orderId), payload).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("Failed to publish {} eventId={} orderId={}", topic, eventId, orderId, ex);
            } else {
                log.info("Published {} eventId={} orderId={}", topic, eventId, orderId);
            }
        });
    }
}
