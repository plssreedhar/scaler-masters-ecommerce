package com.scaler.ecom.user.event;

import java.time.Instant;
import java.util.UUID;

/** Published to Kafka topic "user.registered" after the registration transaction commits. */
public record UserRegisteredEvent(String eventId, Instant occurredAt, Long userId, String email, String fullName) {

    public static UserRegisteredEvent of(Long userId, String email, String fullName, Instant now) {
        return new UserRegisteredEvent(UUID.randomUUID().toString(), now, userId, email, fullName);
    }
}
