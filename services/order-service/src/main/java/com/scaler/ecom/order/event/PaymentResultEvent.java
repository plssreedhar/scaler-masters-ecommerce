package com.scaler.ecom.order.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;

/** Consumed from "payment.completed" / "payment.failed" (produced by payment-service). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentResultEvent(String eventId, Instant occurredAt, Long orderId, String paymentId, String status,
                                 BigDecimal amount, String reason) {
}
