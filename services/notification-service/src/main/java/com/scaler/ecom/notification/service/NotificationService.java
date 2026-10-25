package com.scaler.ecom.notification.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.notification.sender.Notification;
import com.scaler.ecom.notification.sender.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Turns domain events into customer messages. Stateless apart from a bounded set of recently seen eventIds,
 * which suppresses duplicates caused by Kafka redelivery (at-least-once).
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final int DEDUP_CAPACITY = 10_000;

    private final ObjectMapper objectMapper;
    private final NotificationSender sender;
    private final String frontendBaseUrl;
    private final Set<String> recentEventIds = Collections.newSetFromMap(new LinkedHashMap<>(16, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > DEDUP_CAPACITY;
        }
    });

    public NotificationService(ObjectMapper objectMapper, NotificationSender sender,
                               @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this.objectMapper = objectMapper;
        this.sender = sender;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    /** @return true if a notification was sent. */
    public boolean handle(String topic, String payload) {
        JsonNode e;
        try {
            e = objectMapper.readTree(payload);
        } catch (JsonProcessingException ex) {
            log.warn("Malformed event on {} skipped", topic);
            return false;
        }
        String eventId = text(e, "eventId");
        if (eventId != null && !markSeen(eventId)) {
            log.info("Duplicate event {} on {} ignored", eventId, topic);
            return false;
        }
        Optional<Notification> n = render(topic, e, eventId);
        n.ifPresent(sender::send);
        return n.isPresent();
    }

    Optional<Notification> render(String topic, JsonNode e, String eventId) {
        String email = text(e, "email");
        String userRecipient = email != null ? email : "user:" + text(e, "userId");
        String order = text(e, "orderId");
        return switch (topic) {
            case "user.registered" -> Optional.of(new Notification(email, "Welcome to ShopEase, " + text(e, "fullName") + "!",
                    "Your account is ready. Start shopping at " + frontendBaseUrl, eventId));
            case "user.password-reset-requested" -> Optional.of(new Notification(email, "Reset your password",
                    "Use this link within 15 minutes: " + frontendBaseUrl + "/reset-password?token="
                            + text(e, "resetToken") + "\nIf you didn't ask for this, ignore this email.", eventId));
            case "order.created" -> Optional.of(new Notification(userRecipient, "Order #" + order + " received",
                    "Thanks! Total " + text(e, "totalAmount") + " " + text(e, "currency") + " via "
                            + text(e, "paymentMethod") + ". We'll confirm once payment succeeds.", eventId));
            case "payment.completed" -> Optional.of(new Notification(userRecipient, "Order #" + order + " confirmed",
                    "Payment " + text(e, "paymentId") + " of " + text(e, "amount") + " " + text(e, "currency")
                            + " received. Your receipt: " + frontendBaseUrl + "/orders/" + order, eventId));
            case "payment.failed" -> Optional.of(new Notification(userRecipient, "Payment failed for order #" + order,
                    "Reason: " + text(e, "reason") + ". Please try again with another payment method.", eventId));
            case "order.cancelled" -> Optional.of(new Notification(userRecipient, "Order #" + order + " cancelled",
                    "Reason: " + text(e, "reason")
                            + ("PAID".equals(text(e, "previousStatus")) ? ". A refund has been initiated." : "."), eventId));
            case "payment.refunded" -> Optional.of(new Notification(userRecipient, "Refund processed for order #" + order,
                    text(e, "amount") + " " + text(e, "currency") + " will reach your account in 5-7 working days.",
                    eventId));
            default -> Optional.empty();
        };
    }

    private synchronized boolean markSeen(String eventId) {
        return recentEventIds.add(eventId);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }
}
