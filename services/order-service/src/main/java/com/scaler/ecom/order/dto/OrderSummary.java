package com.scaler.ecom.order.dto;

import com.scaler.ecom.order.domain.Order;
import com.scaler.ecom.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderSummary(Long id, OrderStatus status, BigDecimal totalAmount, String currency, int itemCount,
                           LocalDateTime createdAt) {

    public static OrderSummary from(Order o) {
        return new OrderSummary(o.getId(), o.getStatus(), o.getTotalAmount(), o.getCurrency(),
                o.getItems().stream().mapToInt(i -> i.getQuantity()).sum(), o.getCreatedAt());
    }
}
