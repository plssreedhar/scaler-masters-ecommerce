package com.scaler.ecom.payment.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventsListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

    private final ObjectMapper objectMapper;
    private final PaymentService paymentService;

    public OrderEventsListener(ObjectMapper objectMapper, PaymentService paymentService) {
        this.objectMapper = objectMapper;
        this.paymentService = paymentService;
    }

    @KafkaListener(topics = "${app.kafka.topics.order-created}")
    public void onOrderCreated(String payload) {
        OrderCreatedMessage msg = parse(payload, OrderCreatedMessage.class);
        if (msg != null && msg.orderId() != null && msg.totalAmount() != null) {
            paymentService.handleOrderCreated(msg);
        } else {
            log.warn("Skipping invalid order.created: {}", payload);
        }
    }

    @KafkaListener(topics = "${app.kafka.topics.order-cancelled}")
    public void onOrderCancelled(String payload) {
        OrderCancelledMessage msg = parse(payload, OrderCancelledMessage.class);
        if (msg != null && msg.orderId() != null) {
            paymentService.handleOrderCancelled(msg);
        } else {
            log.warn("Skipping invalid order.cancelled: {}", payload);
        }
    }

    private <T> T parse(String payload, Class<T> type) {
        try {
            return objectMapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            log.warn("Malformed {} message skipped", type.getSimpleName(), e);
            return null;
        }
    }
}
