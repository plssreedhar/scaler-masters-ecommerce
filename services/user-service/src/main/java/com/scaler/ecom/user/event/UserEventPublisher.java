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
 * (so consumers never see a user that was rolled back).
 * Known limitation: if Kafka is down at this moment the event is lost (dual-write problem).
 * The Transactional Outbox pattern fixes this — see docs/services/user-service.md.
 */
@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String userRegisteredTopic;

    public UserEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                              @Value("${app.kafka.topics.user-registered}") String userRegisteredTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.userRegisteredTopic = userRegisteredTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(UserRegisteredEvent event) {
        kafkaTemplate.send(userRegisteredTopic, String.valueOf(event.userId()), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} for userId={}", userRegisteredTopic, event.userId(), ex);
                    } else {
                        log.info("Published {} eventId={} userId={}", userRegisteredTopic, event.eventId(), event.userId());
                    }
                });
    }
}
