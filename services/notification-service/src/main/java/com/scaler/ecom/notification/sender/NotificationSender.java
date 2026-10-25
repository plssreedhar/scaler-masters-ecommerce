package com.scaler.ecom.notification.sender;

/** Delivery channel port (SMTP / Amazon SES / SMS in production). */
public interface NotificationSender {

    void send(Notification notification);
}
