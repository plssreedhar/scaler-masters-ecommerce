package com.scaler.ecom.order.event;

import java.time.Instant;

/** Topic "order.cancelled" — previousStatus=PAID tells payment-service a refund is due. Key = orderId. */
public record OrderCancelledEvent(String eventId, Instant occurredAt, Long orderId, Long userId,
                                  String previousStatus, String reason) {
}
