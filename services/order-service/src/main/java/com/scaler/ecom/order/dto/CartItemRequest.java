package com.scaler.ecom.order.dto;

import jakarta.validation.constraints.Min;

public record CartItemRequest(@Min(1) int quantity) {
}
