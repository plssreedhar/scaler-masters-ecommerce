package com.scaler.ecom.product.dto;

import com.scaler.ecom.product.domain.Product;

import java.math.BigDecimal;

public record ProductResponse(Long id, String sku, String name, String description, BigDecimal price,
                              int stockQuantity, boolean inStock, String imageUrl, Long categoryId,
                              String categoryName) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getPrice(),
                p.getStockQuantity(), p.getStockQuantity() > 0, p.getImageUrl(), p.getCategory().getId(),
                p.getCategory().getName());
    }
}
