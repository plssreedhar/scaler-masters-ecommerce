package com.scaler.ecom.order.domain;

import java.util.Map;
import java.util.Set;

/**
 * Order lifecycle (state machine):
 * <pre>
 * PENDING_PAYMENT ──payment.completed──▶ PAID ──admin──▶ SHIPPED ──admin──▶ DELIVERED
 *        │  └──payment.failed──▶ PAYMENT_FAILED
 *        └──customer/admin cancel──▶ CANCELLED ◀── (PAID, PAYMENT_FAILED)
 * </pre>
 */
public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    PAYMENT_FAILED,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING_PAYMENT, Set.of(PAID, PAYMENT_FAILED, CANCELLED),
            PAID, Set.of(SHIPPED, CANCELLED),
            PAYMENT_FAILED, Set.of(CANCELLED),
            SHIPPED, Set.of(DELIVERED),
            DELIVERED, Set.of(),
            CANCELLED, Set.of());

    public boolean canTransitionTo(OrderStatus next) {
        return ALLOWED.get(this).contains(next);
    }

    public boolean isCancellableByCustomer() {
        return this == PENDING_PAYMENT || this == PAID || this == PAYMENT_FAILED;
    }
}
