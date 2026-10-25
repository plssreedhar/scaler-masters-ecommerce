package com.scaler.ecom.order.dto;

import com.scaler.ecom.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusUpdateRequest(@NotNull OrderStatus status, @Size(max = 255) String reason) {
}
