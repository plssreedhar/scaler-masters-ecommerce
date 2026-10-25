package com.scaler.ecom.order.dto;

import com.scaler.ecom.order.domain.Order;
import com.scaler.ecom.order.domain.OrderStatus;
import com.scaler.ecom.order.domain.PaymentMethod;
import com.scaler.ecom.order.domain.ShippingAddress;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(Long id, Long userId, OrderStatus status, BigDecimal totalAmount, String currency,
                            PaymentMethod paymentMethod, String paymentReference, Address shippingAddress,
                            List<Item> items, List<StatusChange> tracking, LocalDateTime createdAt,
                            LocalDateTime updatedAt) {

    public record Address(String recipientName, String phone, String line1, String line2, String city, String state,
                          String postalCode, String country) {
    }

    public record Item(Long productId, String sku, String name, BigDecimal unitPrice, int quantity,
                       BigDecimal lineTotal) {
    }

    public record StatusChange(OrderStatus from, OrderStatus to, String reason, LocalDateTime at) {
    }

    public static OrderResponse from(Order o) {
        ShippingAddress a = o.getShippingAddress();
        return new OrderResponse(o.getId(), o.getUserId(), o.getStatus(), o.getTotalAmount(), o.getCurrency(),
                o.getPaymentMethod(), o.getPaymentReference(),
                new Address(a.getRecipientName(), a.getPhone(), a.getLine1(), a.getLine2(), a.getCity(), a.getState(),
                        a.getPostalCode(), a.getCountry()),
                o.getItems().stream().map(i -> new Item(i.getProductId(), i.getSku(), i.getProductName(),
                        i.getUnitPrice(), i.getQuantity(), i.getLineTotal())).toList(),
                o.getHistory().stream().map(h -> new StatusChange(h.getFromStatus(), h.getToStatus(), h.getReason(),
                        h.getChangedAt())).toList(),
                o.getCreatedAt(), o.getUpdatedAt());
    }
}
