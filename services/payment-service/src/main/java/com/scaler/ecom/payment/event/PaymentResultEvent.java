package com.scaler.ecom.payment.event;

import java.math.BigDecimal;
import java.time.Instant;

/** Published to "payment.completed" / "payment.failed" / "payment.refunded". Key = orderId. */
public record PaymentResultEvent(String eventId, Instant occurredAt, Long orderId, Long userId, String paymentId,
                                 String status, BigDecimal amount, String currency, String reason) {
}
