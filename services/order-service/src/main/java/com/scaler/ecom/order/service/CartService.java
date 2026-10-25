package com.scaler.ecom.order.service;

import com.scaler.ecom.order.cart.CartStore;
import com.scaler.ecom.order.client.ProductClient;
import com.scaler.ecom.order.client.ProductSnapshot;
import com.scaler.ecom.order.config.CartProperties;
import com.scaler.ecom.order.domain.Order;
import com.scaler.ecom.order.dto.CartResponse;
import com.scaler.ecom.order.event.OrderCreatedEvent;
import com.scaler.ecom.order.exception.CartException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CartService {

    private final CartStore cartStore;
    private final ProductClient productClient;
    private final CartProperties props;

    public CartService(CartStore cartStore, ProductClient productClient, CartProperties props) {
        this.cartStore = cartStore;
        this.productClient = productClient;
        this.props = props;
    }

    /** Cart priced live from product-service (one batch call), flagging items that can't be bought right now. */
    public CartResponse view(Long userId) {
        Map<Long, Integer> cart = cartStore.get(userId);
        Map<Long, ProductSnapshot> products = productClient.getProducts(cart.keySet());
        List<CartResponse.Line> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQty = 0;
        boolean allAvailable = true;
        for (Map.Entry<Long, Integer> e : cart.entrySet()) {
            ProductSnapshot p = products.get(e.getKey());
            int qty = e.getValue();
            totalQty += qty;
            if (p == null) {
                allAvailable = false;
                lines.add(new CartResponse.Line(e.getKey(), null, null, null, null, qty, null, false,
                        "No longer available"));
                continue;
            }
            BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(qty));
            String problem = p.stockQuantity() < qty ? "Only " + p.stockQuantity() + " in stock" : null;
            allAvailable &= problem == null;
            subtotal = subtotal.add(lineTotal);
            lines.add(new CartResponse.Line(p.id(), p.sku(), p.name(), p.imageUrl(), p.price(), qty, lineTotal,
                    problem == null, problem));
        }
        return new CartResponse(lines, totalQty, subtotal, Order.CURRENCY, !lines.isEmpty() && allAvailable);
    }

    public CartResponse setItem(Long userId, Long productId, int quantity) {
        if (quantity > props.maxQuantityPerItem()) {
            throw new CartException("Maximum " + props.maxQuantityPerItem() + " units per product");
        }
        Map<Long, Integer> cart = cartStore.get(userId);
        if (!cart.containsKey(productId) && cart.size() >= props.maxDistinctItems()) {
            throw new CartException("Cart can hold at most " + props.maxDistinctItems() + " different products");
        }
        if (!productClient.getProducts(List.of(productId)).containsKey(productId)) {
            throw new CartException("Product not found: " + productId);
        }
        cartStore.setQuantity(userId, productId, quantity);
        return view(userId);
    }

    public CartResponse removeItem(Long userId, Long productId) {
        cartStore.remove(userId, productId);
        return view(userId);
    }

    public void clear(Long userId) {
        cartStore.clear(userId);
    }

    /** Empty the cart only once the order is safely committed. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreated(OrderCreatedEvent event) {
        cartStore.clear(event.userId());
    }
}
