package com.scaler.ecom.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Append-only log entry for every call made to the payment provider. */
@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {

    public enum Type { CHARGE, REFUND }

    public enum Outcome { SUCCESS, FAILURE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(nullable = false, length = 10)
    private String type;

    @Column(nullable = false, length = 10)
    private String outcome;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 255)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected PaymentTransaction() {
        // for JPA
    }

    PaymentTransaction(Payment payment, Type type, Outcome outcome, BigDecimal amount, String detail,
                       LocalDateTime createdAt) {
        this.payment = payment;
        this.type = type.name();
        this.outcome = outcome.name();
        this.amount = amount;
        this.detail = detail;
        this.createdAt = createdAt;
    }

    public String getType() { return type; }
    public String getOutcome() { return outcome; }
    public BigDecimal getAmount() { return amount; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
