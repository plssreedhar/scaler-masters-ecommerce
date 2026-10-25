package com.scaler.ecom.payment.provider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

/**
 * Deterministic fake gateway for demos and tests:
 *  - amount > max-amount → declined ("Amount exceeds limit")
 *  - amount ≤ 0 → declined
 *  - COD → accepted immediately (collected on delivery)
 *  - otherwise approved after a small simulated latency
 */
@Component
public class MockPaymentProvider implements PaymentProvider {

    private final BigDecimal maxAmount;
    private final Duration latency;

    public MockPaymentProvider(@Value("${app.payment.mock.max-amount:100000.00}") BigDecimal maxAmount,
                               @Value("${app.payment.mock.latency:PT0S}") Duration latency) {
        this.maxAmount = maxAmount;
        this.latency = latency;
    }

    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public Result charge(String paymentRef, BigDecimal amount, String currency, String method) {
        simulateLatency();
        if (amount == null || amount.signum() <= 0) {
            return Result.declined("Invalid amount");
        }
        if (amount.compareTo(maxAmount) > 0) {
            return Result.declined("Amount exceeds limit of " + maxAmount + " " + currency);
        }
        String prefix = "COD".equals(method) ? "cod_" : "mock_txn_";
        return Result.ok(prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
    }

    @Override
    public Result refund(String providerTxnId, BigDecimal amount) {
        simulateLatency();
        if (providerTxnId == null) {
            return Result.declined("Nothing to refund");
        }
        return Result.ok("mock_rfnd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
    }

    private void simulateLatency() {
        if (!latency.isZero()) {
            try {
                Thread.sleep(latency.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
