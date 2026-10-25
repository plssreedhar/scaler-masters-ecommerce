package com.scaler.ecom.order.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(List<Line> items, int totalQuantity, BigDecimal subtotal, String currency,
                           boolean checkoutReady) {

    /** available=false when the product was removed from the catalog or stock < requested quantity. */
    public record Line(Long productId, String sku, String name, String imageUrl, BigDecimal unitPrice, int quantity,
                       BigDecimal lineTotal, boolean available, String problem) {
    }
}
