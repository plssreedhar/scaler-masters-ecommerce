package com.scaler.ecom.payment.provider;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MockPaymentProviderTest {

    private final MockPaymentProvider provider = new MockPaymentProvider(new BigDecimal("1000.00"), Duration.ZERO);

    @Test
    void approvesWithinLimit() {
        PaymentProvider.Result r = provider.charge("pay_1", new BigDecimal("999.99"), "INR", "UPI");
        assertThat(r.success()).isTrue();
        assertThat(r.providerTxnId()).startsWith("mock_txn_");
    }

    @Test
    void declinesAboveLimitOrNonPositive() {
        assertThat(provider.charge("pay_1", new BigDecimal("1000.01"), "INR", "CARD").failureReason())
                .contains("exceeds limit");
        assertThat(provider.charge("pay_1", BigDecimal.ZERO, "INR", "CARD").success()).isFalse();
    }

    @Test
    void codIsAcceptedWithCodReference() {
        assertThat(provider.charge("pay_1", new BigDecimal("10"), "INR", "COD").providerTxnId()).startsWith("cod_");
    }

    @Test
    void refundNeedsOriginalTransaction() {
        assertThat(provider.refund("mock_txn_1", BigDecimal.TEN).success()).isTrue();
        assertThat(provider.refund(null, BigDecimal.TEN).success()).isFalse();
    }
}
