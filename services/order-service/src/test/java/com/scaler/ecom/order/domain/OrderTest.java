package com.scaler.ecom.order.domain;

import com.scaler.ecom.order.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 27, 10, 0);

    static Order newOrder() {
        return Order.place(1L, PaymentMethod.UPI,
                new ShippingAddress("Alice", "9876543210", "1 Main St", null, "Kakinada", "AP", "533001", "India"),
                null, NOW);
    }

    @Test
    void placedOrderStartsPendingWithHistoryAndComputesTotals() {
        Order o = newOrder();
        o.addItem(10L, "SKU-10", "Lamp", new BigDecimal("499.50"), 2);
        o.addItem(11L, "SKU-11", "Book", new BigDecimal("250.00"), 1);

        assertThat(o.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(o.getTotalAmount()).isEqualByComparingTo("1249.00");
        assertThat(o.getItems().get(0).getLineTotal()).isEqualByComparingTo("999.00");
        assertThat(o.getHistory()).hasSize(1);
        assertThat(o.getHistory().get(0).getToStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void validTransitionAppendsHistory() {
        Order o = newOrder();
        o.transitionTo(OrderStatus.PAID, "paid", NOW.plusMinutes(1));
        o.transitionTo(OrderStatus.SHIPPED, "shipped", NOW.plusDays(1));

        assertThat(o.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(o.getHistory()).extracting(OrderStatusChange::getToStatus)
                .containsExactly(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.SHIPPED);
    }

    @Test
    void invalidTransitionIsRejected() {
        Order o = newOrder();
        assertThatThrownBy(() -> o.transitionTo(OrderStatus.SHIPPED, "skip payment", NOW))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(o.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @ParameterizedTest
    @CsvSource({
            "PENDING_PAYMENT, PAID, true",
            "PENDING_PAYMENT, PAYMENT_FAILED, true",
            "PENDING_PAYMENT, CANCELLED, true",
            "PENDING_PAYMENT, SHIPPED, false",
            "PAID, SHIPPED, true",
            "PAID, CANCELLED, true",
            "PAID, PENDING_PAYMENT, false",
            "PAYMENT_FAILED, PAID, false",
            "SHIPPED, DELIVERED, true",
            "SHIPPED, CANCELLED, false",
            "DELIVERED, CANCELLED, false",
            "CANCELLED, PAID, false"
    })
    void stateMachine(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }
}
