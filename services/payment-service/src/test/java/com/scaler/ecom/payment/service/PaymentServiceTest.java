package com.scaler.ecom.payment.service;

import com.scaler.ecom.payment.domain.Payment;
import com.scaler.ecom.payment.domain.PaymentStatus;
import com.scaler.ecom.payment.event.OrderCancelledMessage;
import com.scaler.ecom.payment.event.OrderCreatedMessage;
import com.scaler.ecom.payment.event.PaymentEventPublisher;
import com.scaler.ecom.payment.event.PaymentEventPublisher.PaymentChanged;
import com.scaler.ecom.payment.exception.PaymentNotFoundException;
import com.scaler.ecom.payment.provider.MockPaymentProvider;
import com.scaler.ecom.payment.provider.PaymentProvider;
import com.scaler.ecom.payment.repository.PaymentRepository;
import com.scaler.ecom.payment.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private final PaymentRepository repo = mock(PaymentRepository.class);
    private final PaymentProvider provider = spy(new MockPaymentProvider(new BigDecimal("100000.00"), Duration.ZERO));
    private final PaymentEventPublisher publisher = mock(PaymentEventPublisher.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private PaymentService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager txm = mock(PlatformTransactionManager.class);
        when(txm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service = new PaymentService(repo, provider, publisher, events, txm,
                Clock.fixed(Instant.parse("2026-10-28T10:00:00Z"), ZoneOffset.UTC));
        when(repo.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 1L);
            return p;
        });
    }

    private static OrderCreatedMessage order(String amount) {
        return new OrderCreatedMessage("e1", 100L, 1L, new BigDecimal(amount), "INR", "UPI");
    }

    private static Payment completed() {
        Payment p = Payment.charged("pay_x", 100L, 1L, new BigDecimal("999.00"), "INR", "UPI", "MOCK", true,
                "mock_txn_1", null, LocalDateTime.of(2026, 10, 28, 9, 0));
        ReflectionTestUtils.setField(p, "id", 1L);
        return p;
    }

    @Test
    void newOrderIsChargedAndResultPublishedAfterCommit() {
        when(repo.findByOrderId(100L)).thenReturn(Optional.empty());

        service.handleOrderCreated(order("999.00"));

        ArgumentCaptor<PaymentChanged> evt = ArgumentCaptor.forClass(PaymentChanged.class);
        verify(events).publishEvent(evt.capture());
        Payment p = evt.getValue().payment();
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(p.getPaymentRef()).startsWith("pay_");
        assertThat(p.getTransactions()).singleElement()
                .satisfies(t -> assertThat(t.getType()).isEqualTo("CHARGE"));
    }

    @Test
    void declinedChargeIsRecordedAsFailed() {
        when(repo.findByOrderId(100L)).thenReturn(Optional.empty());

        service.handleOrderCreated(order("250000.00"));

        ArgumentCaptor<PaymentChanged> evt = ArgumentCaptor.forClass(PaymentChanged.class);
        verify(events).publishEvent(evt.capture());
        assertThat(evt.getValue().payment().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(evt.getValue().payment().getFailureReason()).contains("exceeds limit");
    }

    @Test
    void redeliveredOrderIsNeverChargedTwice() {
        Payment existing = completed();
        when(repo.findByOrderId(100L)).thenReturn(Optional.of(existing));

        service.handleOrderCreated(order("999.00"));

        verify(provider, never()).charge(any(), any(), any(), any());
        verify(repo, never()).save(any());
        verify(publisher).publish(existing, false);
    }

    @Test
    void cancellingPaidOrderRefunds() {
        Payment p = completed();
        when(repo.findByOrderId(100L)).thenReturn(Optional.of(p));
        when(repo.findById(1L)).thenReturn(Optional.of(p));

        service.handleOrderCancelled(new OrderCancelledMessage("e2", 100L, 1L, "PAID", "changed mind"));

        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(p.getTransactions()).extracting(t -> t.getType()).containsExactly("CHARGE", "REFUND");
        verify(events).publishEvent(any(PaymentChanged.class));
    }

    @Test
    void cancellingUnpaidOrderDoesNothing() {
        service.handleOrderCancelled(new OrderCancelledMessage("e2", 100L, 1L, "PENDING_PAYMENT", null));

        verifyNoInteractions(repo, events);
    }

    @Test
    void refundIsIdempotent() {
        Payment p = completed();
        p.recordRefund(true, "mock_rfnd_1", LocalDateTime.of(2026, 10, 28, 9, 30));
        when(repo.findByOrderId(100L)).thenReturn(Optional.of(p));

        service.handleOrderCancelled(new OrderCancelledMessage("e3", 100L, 1L, "PAID", null));

        verify(provider, never()).refund(any(), any());
        assertThat(p.getTransactions()).hasSize(2);
    }

    @Test
    void receiptVisibleToOwnerAndAdminOnly() {
        when(repo.findWithTransactionsByOrderId(100L)).thenReturn(Optional.of(completed()));

        assertThat(service.getForOrder(100L, new AuthenticatedUser(1L, "a@x.io", "CUSTOMER")).paymentId())
                .isEqualTo("pay_x");
        assertThat(service.getForOrder(100L, new AuthenticatedUser(9L, "ad@x.io", "ADMIN")).status())
                .isEqualTo(PaymentStatus.COMPLETED);
        assertThatThrownBy(() -> service.getForOrder(100L, new AuthenticatedUser(2L, "b@x.io", "CUSTOMER")))
                .isInstanceOf(PaymentNotFoundException.class);
    }
}
