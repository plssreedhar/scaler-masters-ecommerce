package com.scaler.ecom.payment.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Consumed from "order.cancelled". previousStatus=PAID means money was captured and must be refunded. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCancelledMessage(String eventId, Long orderId, Long userId, String previousStatus, String reason) {
}
