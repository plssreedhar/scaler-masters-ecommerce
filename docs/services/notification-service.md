# notification-service

Port **8085** · no database · Consumes `user.registered`, `user.password-reset-requested`, `order.created`,
`order.cancelled`, `payment.completed`, `payment.failed`, `payment.refunded`.

One `@KafkaListener` over all topics; the topic picks the template (welcome, reset link, order received,
order confirmed + receipt link, payment failed, cancelled/refund notice, refund processed).

- **Channel = `NotificationSender` interface.** `LoggingNotificationSender` prints the email to the log (demo);
  an SES/SMTP sender is a drop-in replacement (original HLD: Amazon SES).
- **Duplicate suppression:** bounded in-memory set of the last 10,000 `eventId`s (Kafka is at-least-once).
  Production: persist processed ids (Redis SET with TTL) so restarts don't resend.
- Order/payment events carry `userId`, not email → recipient shown as `user:{id}`. Improvement: include email in
  `order.created` or look it up from user-service.

Tests: `NotificationServiceTest` — each template, duplicate sent once, unknown topic / malformed JSON ignored.
