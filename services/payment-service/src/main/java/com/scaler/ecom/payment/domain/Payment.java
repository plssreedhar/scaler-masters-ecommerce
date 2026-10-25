package com.scaler.ecom.payment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_ref", nullable = false, unique = true, length = 40, updatable = false)
    private String paymentRef;

    @Column(name = "order_id", nullable = false, unique = true, updatable = false)
    private Long orderId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3, columnDefinition = "CHAR(3)")
    private String currency;

    @Column(nullable = false, length = 20)
    private String method;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "provider_txn_id", length = 64)
    private String providerTxnId;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<PaymentTransaction> transactions = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private long version;

    protected Payment() {
        // for JPA
    }

    /** Records the outcome of the initial charge attempt. */
    public static Payment charged(String paymentRef, Long orderId, Long userId, BigDecimal amount, String currency,
                                  String method, String provider, boolean success, String providerTxnId,
                                  String failureReason, LocalDateTime now) {
        Payment p = new Payment();
        p.paymentRef = paymentRef;
        p.orderId = orderId;
        p.userId = userId;
        p.amount = amount;
        p.currency = currency;
        p.method = method;
        p.provider = provider;
        p.status = success ? PaymentStatus.COMPLETED : PaymentStatus.FAILED;
        p.providerTxnId = providerTxnId;
        p.failureReason = failureReason;
        p.createdAt = now;
        p.updatedAt = now;
        p.transactions.add(new PaymentTransaction(p, PaymentTransaction.Type.CHARGE,
                success ? PaymentTransaction.Outcome.SUCCESS : PaymentTransaction.Outcome.FAILURE, amount,
                success ? providerTxnId : failureReason, now));
        return p;
    }

    public void recordRefund(boolean success, String detail, LocalDateTime now) {
        transactions.add(new PaymentTransaction(this, PaymentTransaction.Type.REFUND,
                success ? PaymentTransaction.Outcome.SUCCESS : PaymentTransaction.Outcome.FAILURE, amount, detail, now));
        if (success) {
            status = PaymentStatus.REFUNDED;
        }
        updatedAt = now;
    }

    public Long getId() { return id; }
    public String getPaymentRef() { return paymentRef; }
    public Long getOrderId() { return orderId; }
    public Long getUserId() { return userId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getMethod() { return method; }
    public PaymentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getProvider() { return provider; }
    public String getProviderTxnId() { return providerTxnId; }
    public List<PaymentTransaction> getTransactions() { return Collections.unmodifiableList(transactions); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
