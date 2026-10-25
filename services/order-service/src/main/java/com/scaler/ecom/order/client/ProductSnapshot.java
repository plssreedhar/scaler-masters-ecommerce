package com.scaler.ecom.order.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** The subset of product-service's ProductResponse that ordering needs (unknown JSON fields are ignored). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductSnapshot(Long id, String sku, String name, BigDecimal price, int stockQuantity, String imageUrl) {
}
