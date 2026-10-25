package com.scaler.ecom.order.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.cart")
public record CartProperties(@NotNull Duration ttl, @Min(1) int maxQuantityPerItem, @Min(1) int maxDistinctItems) {
}
