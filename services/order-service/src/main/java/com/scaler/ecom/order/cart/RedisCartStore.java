package com.scaler.ecom.order.cart;

import com.scaler.ecom.order.config.CartProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cart = one Redis hash per user: key "ecom:cart:{userId}", field = productId, value = quantity.
 * O(1) item updates, whole cart in one HGETALL, sliding TTL so abandoned carts expire.
 * Prices are NOT stored — they're always read live from product-service.
 */
@Component
public class RedisCartStore implements CartStore {

    private final StringRedisTemplate redis;
    private final CartProperties props;

    public RedisCartStore(StringRedisTemplate redis, CartProperties props) {
        this.redis = redis;
        this.props = props;
    }

    static String key(Long userId) {
        return "ecom:cart:" + userId;
    }

    @Override
    public Map<Long, Integer> get(Long userId) {
        Map<Object, Object> raw = redis.opsForHash().entries(key(userId));
        Map<Long, Integer> cart = new LinkedHashMap<>();
        raw.forEach((k, v) -> cart.put(Long.valueOf(k.toString()), Integer.valueOf(v.toString())));
        return cart;
    }

    @Override
    public void setQuantity(Long userId, Long productId, int quantity) {
        redis.opsForHash().put(key(userId), productId.toString(), Integer.toString(quantity));
        redis.expire(key(userId), props.ttl());
    }

    @Override
    public void remove(Long userId, Long productId) {
        redis.opsForHash().delete(key(userId), productId.toString());
    }

    @Override
    public void clear(Long userId) {
        redis.delete(key(userId));
    }
}
