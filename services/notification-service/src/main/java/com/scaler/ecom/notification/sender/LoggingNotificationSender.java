package com.scaler.ecom.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Dev/demo channel: writes the email to the log. Swap for an SES/SMTP implementation without touching the rest. */
@Component
public class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public void send(Notification n) {
        log.info("""

                ======== EMAIL ========
                To:      {}
                Subject: {}
                {}
                (event {})
                =======================""", n.recipient(), n.subject(), n.body(), n.sourceEventId());
    }
}
