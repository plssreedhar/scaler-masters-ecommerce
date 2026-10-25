package com.scaler.ecom.order.domain;

import com.scaler.ecom.order.exception.InvalidStatusTransitionException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Order aggregate root: items, shipping snapshot, status + history. All state changes go through here. */
// Entity name avoids the JPQL reserved word ORDER in derived queries.
@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class Order {

    public static final String CURRENCY = "INR";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3, columnDefinition = "CHAR(3)")
    private String currency = CURRENCY;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "idempotency_key", length = 64, updatable = false)
    private String idempotencyKey;

    @Embedded
    private ShippingAddress shippingAddress;

    @Column(name = "payment_reference", length = 64)
    private String paymentReference;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50) // order-history page loads all items in one extra query, not one per order
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt, id")
    private List<OrderStatusChange> history = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private long version;

    protected Order() {
        // for JPA
    }

    public static Order place(Long userId, PaymentMethod method, ShippingAddress address, String idempotencyKey,
                              LocalDateTime now) {
        Order o = new Order();
        o.userId = userId;
        o.paymentMethod = method;
        o.shippingAddress = address;
        o.idempotencyKey = idempotencyKey;
        o.status = OrderStatus.PENDING_PAYMENT;
        o.createdAt = now;
        o.updatedAt = now;
        o.history.add(new OrderStatusChange(o, null, OrderStatus.PENDING_PAYMENT, "Order placed", now));
        return o;
    }

    public void addItem(Long productId, String sku, String name, BigDecimal unitPrice, int quantity) {
        OrderItem item = new OrderItem(this, productId, sku, name, unitPrice, quantity);
        items.add(item);
        totalAmount = totalAmount.add(item.getLineTotal());
    }

    /** Applies a lifecycle transition; throws if the state machine forbids it. */
    public void transitionTo(OrderStatus next, String reason, LocalDateTime now) {
        if (!status.canTransitionTo(next)) {
            throw new InvalidStatusTransitionException(id, status, next);
        }
        history.add(new OrderStatusChange(this, status, next, reason, now));
        status = next;
        updatedAt = now;
    }

    public void recordPaymentReference(String reference) {
        this.paymentReference = reference;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCurrency() { return currency; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public ShippingAddress getShippingAddress() { return shippingAddress; }
    public String getPaymentReference() { return paymentReference; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }
    public List<OrderStatusChange> getHistory() { return Collections.unmodifiableList(history); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
