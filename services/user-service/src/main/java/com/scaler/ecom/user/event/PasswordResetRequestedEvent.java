package com.scaler.ecom.user.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Published to "user.password-reset-requested"; notification-service turns it into an email with a reset link.
 * Carries the raw one-time token (the DB stores only its hash). Topic must not be readable by untrusted consumers.
 */
public record PasswordResetRequestedEvent(String eventId, Instant occurredAt, Long userId, String email,
                                          String fullName, String resetToken, Instant expiresAt) {

    public static PasswordResetRequestedEvent of(Long userId, String email, String fullName, String resetToken,
                                                 Instant expiresAt, Instant now) {
        return new PasswordResetRequestedEvent(UUID.randomUUID().toString(), now, userId, email, fullName,
                resetToken, expiresAt);
    }
}
