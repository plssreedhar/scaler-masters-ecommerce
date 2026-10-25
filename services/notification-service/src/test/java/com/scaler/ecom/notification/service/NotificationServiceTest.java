package com.scaler.ecom.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.notification.sender.Notification;
import com.scaler.ecom.notification.sender.NotificationSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class NotificationServiceTest {

    private final NotificationSender sender = mock(NotificationSender.class);
    private final NotificationService service = new NotificationService(new ObjectMapper(), sender, "https://shop.test");

    private Notification sent() {
        ArgumentCaptor<Notification> c = ArgumentCaptor.forClass(Notification.class);
        verify(sender).send(c.capture());
        return c.getValue();
    }

    @Test
    void welcomeEmailGoesToRegisteredAddress() {
        service.handle("user.registered", """
                {"eventId":"e1","userId":1,"email":"alice@example.com","fullName":"Alice"}""");

        Notification n = sent();
        assertThat(n.recipient()).isEqualTo("alice@example.com");
        assertThat(n.subject()).contains("Alice");
    }

    @Test
    void passwordResetContainsLinkWithToken() {
        service.handle("user.password-reset-requested", """
                {"eventId":"e2","userId":1,"email":"alice@example.com","resetToken":"abc123"}""");

        assertThat(sent().body()).contains("https://shop.test/reset-password?token=abc123");
    }

    @Test
    void paymentCompletedConfirmsOrder() {
        service.handle("payment.completed", """
                {"eventId":"e3","orderId":100,"userId":1,"paymentId":"pay_1","amount":999.0,"currency":"INR"}""");

        Notification n = sent();
        assertThat(n.recipient()).isEqualTo("user:1");
        assertThat(n.subject()).isEqualTo("Order #100 confirmed");
        assertThat(n.body()).contains("pay_1");
    }

    @Test
    void cancelledPaidOrderMentionsRefund() {
        service.handle("order.cancelled", """
                {"eventId":"e4","orderId":100,"userId":1,"previousStatus":"PAID","reason":"changed mind"}""");

        assertThat(sent().body()).contains("refund");
    }

    @Test
    void duplicateEventIsSentOnce() {
        String payload = """
                {"eventId":"dup","orderId":100,"userId":1,"reason":"declined"}""";
        service.handle("payment.failed", payload);
        service.handle("payment.failed", payload);

        verify(sender, times(1)).send(any());
    }

    @Test
    void unknownTopicAndMalformedJsonAreIgnored() {
        assertThat(service.handle("inventory.updated", "{\"eventId\":\"x\"}")).isFalse();
        assertThat(service.handle("payment.failed", "not json")).isFalse();
        verify(sender, never()).send(any());
    }
}
