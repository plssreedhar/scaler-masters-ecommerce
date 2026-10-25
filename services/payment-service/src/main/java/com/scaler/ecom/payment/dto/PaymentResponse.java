package com.scaler.ecom.payment.dto;

import com.scaler.ecom.payment.domain.Payment;
import com.scaler.ecom.payment.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Payment receipt (PRD 5.3) including the transaction log. */
public record PaymentResponse(String paymentId, Long orderId, BigDecimal amount, String currency, String method,
                              PaymentStatus status, String failureReason, String provider, String providerTxnId,
                              LocalDateTime createdAt, List<Txn> transactions) {

    public record Txn(String type, String outcome, BigDecimal amount, String detail, LocalDateTime at) {
    }

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getPaymentRef(), p.getOrderId(), p.getAmount(), p.getCurrency(), p.getMethod(),
                p.getStatus(), p.getFailureReason(), p.getProvider(), p.getProviderTxnId(), p.getCreatedAt(),
                p.getTransactions().stream().map(t -> new Txn(t.getType(), t.getOutcome(), t.getAmount(),
                        t.getDetail(), t.getCreatedAt())).toList());
    }
}
