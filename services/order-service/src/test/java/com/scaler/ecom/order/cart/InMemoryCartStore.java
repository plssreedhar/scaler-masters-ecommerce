package com.scaler.ecom.order.cart;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Test double for the Redis cart. */
public class InMemoryCartStore implements CartStore {

    private final Map<Long, Map<Long, Integer>> carts = new HashMap<>();

    @Override
    public Map<Long, Integer> get(Long userId) {
        return new LinkedHashMap<>(carts.getOrDefault(userId, Map.of()));
    }

    @Override
    public void setQuantity(Long userId, Long productId, int quantity) {
        carts.computeIfAbsent(userId, k -> new LinkedHashMap<>()).put(productId, quantity);
    }

    @Override
    public void remove(Long userId, Long productId) {
        carts.getOrDefault(userId, new HashMap<>()).remove(productId);
    }

    @Override
    public void clear(Long userId) {
        carts.remove(userId);
    }
}
