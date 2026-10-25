package com.scaler.ecom.payment.service;

import com.scaler.ecom.payment.domain.Payment;
import com.scaler.ecom.payment.domain.PaymentStatus;
import com.scaler.ecom.payment.dto.PaymentResponse;
import com.scaler.ecom.payment.event.OrderCancelledMessage;
import com.scaler.ecom.payment.event.OrderCreatedMessage;
import com.scaler.ecom.payment.event.PaymentEventPublisher;
import com.scaler.ecom.payment.event.PaymentEventPublisher.PaymentChanged;
import com.scaler.ecom.payment.exception.PaymentNotFoundException;
import com.scaler.ecom.payment.provider.PaymentProvider;
import com.scaler.ecom.payment.repository.PaymentRepository;
import com.scaler.ecom.payment.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Saga participant:
 *  order.created   → charge once per order (unique order_id) → payment.completed | payment.failed
 *  order.cancelled → if the order was PAID, refund → payment.refunded
 * Provider calls happen outside DB transactions; every attempt is written to the transaction log.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository repository;
    private final PaymentProvider provider;
    private final PaymentEventPublisher publisher;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PaymentService(PaymentRepository repository, PaymentProvider provider, PaymentEventPublisher publisher,
                          ApplicationEventPublisher events, PlatformTransactionManager txManager, Clock clock) {
        this.repository = repository;
        this.provider = provider;
        this.publisher = publisher;
        this.events = events;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    public void handleOrderCreated(OrderCreatedMessage msg) {
        Optional<Payment> existing = tx.execute(s -> repository.findByOrderId(msg.orderId()));
        if (existing != null && existing.isPresent()) {
            // Redelivery (at-least-once Kafka): never charge twice; re-announce the original outcome.
            log.info("Order {} already has payment {} ({}); re-publishing result", msg.orderId(),
                    existing.get().getPaymentRef(), existing.get().getStatus());
            publisher.publish(existing.get(), false);
            return;
        }
        String paymentRef = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        PaymentProvider.Result result = provider.charge(paymentRef, msg.totalAmount(), msg.currency(),
                msg.paymentMethod());
        try {
            tx.executeWithoutResult(s -> {
                Payment payment = repository.save(Payment.charged(paymentRef, msg.orderId(), msg.userId(),
                        msg.totalAmount(), msg.currency(), msg.paymentMethod(), provider.name(), result.success(),
                        result.providerTxnId(), result.failureReason(), now()));
                events.publishEvent(new PaymentChanged(payment, false));
            });
        } catch (DataIntegrityViolationException e) {
            // A concurrent consumer recorded this order first (unique order_id). In production the duplicate
            // provider charge would be voided via the provider's idempotency key; the mock has nothing to void.
            log.warn("Duplicate payment attempt for order {} ignored", msg.orderId());
        }
    }

    public void handleOrderCancelled(OrderCancelledMessage msg) {
        if (!"PAID".equals(msg.previousStatus())) {
            return; // nothing was captured
        }
        Optional<Payment> found = tx.execute(s -> repository.findByOrderId(msg.orderId()));
        if (found == null || found.isEmpty() || found.get().getStatus() != PaymentStatus.COMPLETED) {
            log.info("No refundable payment for cancelled order {}", msg.orderId());
            return; // unknown, failed, or already refunded → idempotent no-op
        }
        Payment payment = found.get();
        PaymentProvider.Result result = provider.refund(payment.getProviderTxnId(), payment.getAmount());
        tx.executeWithoutResult(s -> {
            Payment p = repository.findById(payment.getId()).orElseThrow();
            if (p.getStatus() != PaymentStatus.COMPLETED) {
                return;
            }
            p.recordRefund(result.success(), result.success() ? result.providerTxnId() : result.failureReason(), now());
            if (result.success()) {
                events.publishEvent(new PaymentChanged(p, true));
            }
        });
    }

    @Transactional(readOnly = true)
    public PaymentResponse getForOrder(Long orderId, AuthenticatedUser caller) {
        return repository.findWithTransactionsByOrderId(orderId)
                .filter(p -> "ADMIN".equals(caller.role()) || p.getUserId().equals(caller.id()))
                .map(PaymentResponse::from)
                .orElseThrow(() -> new PaymentNotFoundException(orderId));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
    }
}
