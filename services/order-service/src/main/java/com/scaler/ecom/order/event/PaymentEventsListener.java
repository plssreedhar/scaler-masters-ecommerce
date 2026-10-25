package com.scaler.ecom.order.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Saga step: payment-service reports the outcome of charging an order.
 * Handlers are idempotent (state-machine guarded), so Kafka redelivery is harmless.
 * Malformed messages are logged and skipped so one bad record can't block the partition.
 */
@Component
public class PaymentEventsListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventsListener.class);

    private final ObjectMapper objectMapper;
    private final OrderService orderService;

    public PaymentEventsListener(ObjectMapper objectMapper, OrderService orderService) {
        this.objectMapper = objectMapper;
        this.orderService = orderService;
    }

    @KafkaListener(topics = "${app.kafka.topics.payment-completed}")
    public void onPaymentCompleted(String payload) {
        PaymentResultEvent e = parse(payload);
        if (e != null) {
            orderService.onPaymentCompleted(e.orderId(), e.paymentId());
        }
    }

    @KafkaListener(topics = "${app.kafka.topics.payment-failed}")
    public void onPaymentFailed(String payload) {
        PaymentResultEvent e = parse(payload);
        if (e != null) {
            orderService.onPaymentFailed(e.orderId(), e.reason());
        }
    }

    private PaymentResultEvent parse(String payload) {
        try {
            PaymentResultEvent e = objectMapper.readValue(payload, PaymentResultEvent.class);
            if (e.orderId() == null) {
                log.warn("Skipping payment event without orderId: {}", payload);
                return null;
            }
            return e;
        } catch (JsonProcessingException ex) {
            log.warn("Skipping malformed payment event: {}", payload, ex);
            return null;
        }
    }
}
