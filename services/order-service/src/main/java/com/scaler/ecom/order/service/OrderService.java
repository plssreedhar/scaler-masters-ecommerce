package com.scaler.ecom.order.service;

import com.scaler.ecom.order.cart.CartStore;
import com.scaler.ecom.order.client.AddressSnapshot;
import com.scaler.ecom.order.client.ProductClient;
import com.scaler.ecom.order.client.ProductSnapshot;
import com.scaler.ecom.order.client.UserClient;
import com.scaler.ecom.order.domain.Order;
import com.scaler.ecom.order.domain.OrderStatus;
import com.scaler.ecom.order.domain.ShippingAddress;
import com.scaler.ecom.order.dto.CheckoutRequest;
import com.scaler.ecom.order.dto.OrderResponse;
import com.scaler.ecom.order.dto.OrderSummary;
import com.scaler.ecom.order.dto.PageResponse;
import com.scaler.ecom.order.event.OrderCancelledEvent;
import com.scaler.ecom.order.event.OrderCreatedEvent;
import com.scaler.ecom.order.exception.CartException;
import com.scaler.ecom.order.exception.CheckoutConflictException;
import com.scaler.ecom.order.exception.InvalidStatusTransitionException;
import com.scaler.ecom.order.exception.OrderNotFoundException;
import com.scaler.ecom.order.repository.OrderRepository;
import com.scaler.ecom.order.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final CartStore cartStore;
    private final ProductClient productClient;
    private final UserClient userClient;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, CartStore cartStore, ProductClient productClient,
                        UserClient userClient, ApplicationEventPublisher events, PlatformTransactionManager txManager,
                        Clock clock) {
        this.orderRepository = orderRepository;
        this.cartStore = cartStore;
        this.productClient = productClient;
        this.userClient = userClient;
        this.events = events;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    public record CheckoutResult(OrderResponse order, boolean replayed) {
    }

    /**
     * Checkout = validate cart against live catalog → snapshot address + prices → persist order (PENDING_PAYMENT)
     * → after commit: publish order.created and clear the cart.
     * Remote calls happen BEFORE the DB transaction opens, so no connection is held while waiting on the network.
     * Idempotency-Key: a retried request with the same key returns the original order instead of a duplicate.
     */
    public CheckoutResult checkout(Long userId, CheckoutRequest req, String idempotencyKey, String authorization) {
        String key = normalizeKey(idempotencyKey);
        if (key != null) {
            var existing = tx.execute(s -> orderRepository.findByUserIdAndIdempotencyKey(userId, key)
                    .map(OrderResponse::from).orElse(null));
            if (existing != null) {
                return new CheckoutResult(existing, true);
            }
        }

        Map<Long, Integer> cart = cartStore.get(userId);
        if (cart.isEmpty()) {
            throw new CartException("Cart is empty");
        }
        Map<Long, ProductSnapshot> products = productClient.getProducts(cart.keySet());
        List<String> problems = new ArrayList<>();
        cart.forEach((productId, qty) -> {
            ProductSnapshot p = products.get(productId);
            if (p == null) {
                problems.add("Product " + productId + " is no longer available");
            } else if (p.stockQuantity() < qty) {
                problems.add(p.name() + ": only " + p.stockQuantity() + " in stock, " + qty + " requested");
            }
        });
        if (!problems.isEmpty()) {
            throw new CheckoutConflictException(problems);
        }
        AddressSnapshot a = userClient.getMyAddress(req.addressId(), authorization);

        try {
            OrderResponse created = tx.execute(s -> {
                LocalDateTime now = now();
                Order order = Order.place(userId, req.paymentMethod(),
                        new ShippingAddress(a.recipientName(), a.phone(), a.line1(), a.line2(), a.city(), a.state(),
                                a.postalCode(), a.country()), key, now);
                cart.forEach((productId, qty) -> {
                    ProductSnapshot p = products.get(productId);
                    order.addItem(p.id(), p.sku(), p.name(), p.price(), qty);
                });
                Order saved = orderRepository.saveAndFlush(order);
                events.publishEvent(new OrderCreatedEvent(UUID.randomUUID().toString(), clock.instant(),
                        saved.getId(), userId, saved.getTotalAmount(), saved.getCurrency(),
                        saved.getPaymentMethod().name(),
                        saved.getItems().stream().map(i -> new OrderCreatedEvent.Item(i.getProductId(), i.getSku(),
                                i.getQuantity(), i.getUnitPrice())).toList()));
                return OrderResponse.from(saved);
            });
            return new CheckoutResult(created, false);
        } catch (DataIntegrityViolationException e) {
            // Two concurrent requests with the same Idempotency-Key: the unique index lets only one win.
            if (key == null) {
                throw e;
            }
            return new CheckoutResult(tx.execute(s -> orderRepository.findByUserIdAndIdempotencyKey(userId, key)
                    .map(OrderResponse::from).orElseThrow(() -> e)), true);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummary> listMine(Long userId, int page, int size) {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("page must be >= 0 and size >= 1");
        }
        return PageResponse.of(orderRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId,
                PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE))), OrderSummary::from);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long orderId, AuthenticatedUser caller) {
        return OrderResponse.from(loadVisible(orderId, caller));
    }

    @Transactional
    public OrderResponse cancel(Long orderId, AuthenticatedUser caller, String reason) {
        Order order = loadVisible(orderId, caller);
        OrderStatus previous = order.getStatus();
        if (!previous.isCancellableByCustomer()) {
            throw new InvalidStatusTransitionException(orderId, previous,
                    OrderStatus.CANCELLED);
        }
        String why = reason == null || reason.isBlank() ? "Cancelled by " + (isAdmin(caller) ? "admin" : "customer")
                : reason.trim();
        order.transitionTo(OrderStatus.CANCELLED, why, now());
        events.publishEvent(new OrderCancelledEvent(UUID.randomUUID().toString(), clock.instant(), orderId,
                order.getUserId(), previous.name(), why));
        return OrderResponse.from(order);
    }

    /** ADMIN fulfilment updates. Payment states are driven only by payment events, never by this endpoint. */
    @Transactional
    public OrderResponse updateFulfilmentStatus(Long orderId, OrderStatus next, String reason) {
        if (next != OrderStatus.SHIPPED && next != OrderStatus.DELIVERED) {
            throw new IllegalArgumentException("Only SHIPPED or DELIVERED can be set manually; use cancel to cancel");
        }
        Order order = orderRepository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        order.transitionTo(next, reason == null || reason.isBlank() ? "Updated by admin" : reason.trim(), now());
        return OrderResponse.from(order);
    }

    @Transactional
    public void onPaymentCompleted(Long orderId, String paymentReference) {
        orderRepository.findById(orderId).ifPresentOrElse(order -> {
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                order.recordPaymentReference(paymentReference);
                order.transitionTo(OrderStatus.PAID, "Payment " + paymentReference + " captured", now());
            } else if (order.getStatus() != OrderStatus.PAID) {
                log.warn("Payment {} completed for order {} in status {} — needs refund", paymentReference, orderId,
                        order.getStatus());
            }
        }, () -> log.warn("payment.completed for unknown order {}", orderId));
    }

    @Transactional
    public void onPaymentFailed(Long orderId, String reason) {
        orderRepository.findById(orderId).ifPresentOrElse(order -> {
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                order.transitionTo(OrderStatus.PAYMENT_FAILED, reason == null ? "Payment failed" : reason, now());
            }
        }, () -> log.warn("payment.failed for unknown order {}", orderId));
    }

    /** Customers see only their own orders (others → 404, not 403); ADMIN sees all. */
    private Order loadVisible(Long orderId, AuthenticatedUser caller) {
        return orderRepository.findWithItemsById(orderId)
                .filter(o -> isAdmin(caller) || o.getUserId().equals(caller.id()))
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private static boolean isAdmin(AuthenticatedUser u) {
        return "ADMIN".equals(u.role());
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String k = key.trim();
        if (k.length() > 64) {
            throw new IllegalArgumentException("Idempotency-Key must be at most 64 characters");
        }
        return k;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
    }
}
