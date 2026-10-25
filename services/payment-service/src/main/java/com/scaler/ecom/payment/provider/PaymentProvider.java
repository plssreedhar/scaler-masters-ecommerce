package com.scaler.ecom.payment.provider;

import java.math.BigDecimal;

/** Port to an external payment gateway (Razorpay/Stripe in production; a mock here). */
public interface PaymentProvider {

    String name();

    Result charge(String paymentRef, BigDecimal amount, String currency, String method);

    Result refund(String providerTxnId, BigDecimal amount);

    record Result(boolean success, String providerTxnId, String failureReason) {

        public static Result ok(String txnId) {
            return new Result(true, txnId, null);
        }

        public static Result declined(String reason) {
            return new Result(false, null, reason);
        }
    }
}
