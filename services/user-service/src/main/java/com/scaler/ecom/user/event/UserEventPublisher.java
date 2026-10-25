package com.scaler.ecom.user.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bridges in-process domain events to Kafka, only after the DB transaction commits
 * (so consumers never see data that was rolled back).
 * Known limitation: if Kafka is down at this moment the event is lost (dual-write problem).
 * The Transactional Outbox pattern fixes this — see docs/services/user-service.md.
 */
@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String userRegisteredTopic;
    private final String passwordResetRequestedTopic;

    public UserEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                              @Value("${app.kafka.topics.user-registered}") String userRegisteredTopic,
                              @Value("${app.kafka.topics.password-reset-requested}") String passwordResetRequestedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.userRegisteredTopic = userRegisteredTopic;
        this.passwordResetRequestedTopic = passwordResetRequestedTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(UserRegisteredEvent event) {
        send(userRegisteredTopic, event.userId(), event.eventId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PasswordResetRequestedEvent event) {
        send(passwordResetRequestedTopic, event.userId(), event.eventId(), event);
    }

    private void send(String topic, Long userId, String eventId, Object payload) {
        kafkaTemplate.send(topic, String.valueOf(userId), payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} eventId={} userId={}", topic, eventId, userId, ex);
                    } else {
                        log.info("Published {} eventId={} userId={}", topic, eventId, userId);
                    }
                });
    }
}
