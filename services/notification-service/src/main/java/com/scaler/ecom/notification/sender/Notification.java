package com.scaler.ecom.notification.sender;

/** A rendered message. recipient is an email address, or "user:{id}" when the event carries only a user id. */
public record Notification(String recipient, String subject, String body, String sourceEventId) {
}
