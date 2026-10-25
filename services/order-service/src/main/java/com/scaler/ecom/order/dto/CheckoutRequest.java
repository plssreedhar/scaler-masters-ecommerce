package com.scaler.ecom.order.dto;

import com.scaler.ecom.order.domain.PaymentMethod;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull Long addressId, @NotNull PaymentMethod paymentMethod) {
}
