package com.scaler.ecom.payment.event;

import com.scaler.ecom.payment.domain.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.util.UUID;

@Component
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    /** In-process signal raised inside the DB transaction; Kafka publish happens after commit. */
    public record PaymentChanged(Payment payment, boolean refund) {
    }

    private final KafkaTemplate<String, Object> kafka;
    private final Clock clock;
    private final String completedTopic;
    private final String failedTopic;
    private final String refundedTopic;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafka, Clock clock,
                                 @Value("${app.kafka.topics.payment-completed}") String completedTopic,
                                 @Value("${app.kafka.topics.payment-failed}") String failedTopic,
                                 @Value("${app.kafka.topics.payment-refunded}") String refundedTopic) {
        this.kafka = kafka;
        this.clock = clock;
        this.completedTopic = completedTopic;
        this.failedTopic = failedTopic;
        this.refundedTopic = refundedTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(PaymentChanged change) {
        publish(change.payment(), change.refund());
    }

    /** Also used directly to re-announce an existing result when order.created is redelivered. */
    public void publish(Payment p, boolean refund) {
        String topic = refund ? refundedTopic : switch (p.getStatus()) {
            case COMPLETED, REFUNDED -> completedTopic;
            case FAILED -> failedTopic;
        };
        PaymentResultEvent event = new PaymentResultEvent(UUID.randomUUID().toString(), clock.instant(),
                p.getOrderId(), p.getUserId(), p.getPaymentRef(), refund ? "REFUNDED" : p.getStatus().name(),
                p.getAmount(), p.getCurrency(), p.getFailureReason());
        kafka.send(topic, String.valueOf(p.getOrderId()), event).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("Failed to publish {} for order {}", topic, p.getOrderId(), ex);
            } else {
                log.info("Published {} paymentId={} orderId={}", topic, p.getPaymentRef(), p.getOrderId());
            }
        });
    }
}
