package com.scaler.ecom.order.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Topic "order.created" — consumed by payment-service to charge the order. Key = orderId. */
public record OrderCreatedEvent(String eventId, Instant occurredAt, Long orderId, Long userId, BigDecimal totalAmount,
                                String currency, String paymentMethod, List<Item> items) {

    public record Item(Long productId, String sku, int quantity, BigDecimal unitPrice) {
    }
}
