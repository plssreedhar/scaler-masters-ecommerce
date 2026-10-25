package com.scaler.ecom.order.cart;

import java.util.Map;

/** Persistence port for carts: productId → quantity per user. */
public interface CartStore {

    Map<Long, Integer> get(Long userId);

    void setQuantity(Long userId, Long productId, int quantity);

    void remove(Long userId, Long productId);

    void clear(Long userId);
}
