package com.scaler.ecom.payment.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** Consumed from "order.created" (produced by order-service). Only the fields payment needs. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCreatedMessage(String eventId, Long orderId, Long userId, BigDecimal totalAmount, String currency,
                                  String paymentMethod) {
}
