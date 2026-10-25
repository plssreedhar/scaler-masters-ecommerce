package com.scaler.ecom.notification.listener;

import com.scaler.ecom.notification.service.NotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Single listener for every customer-facing event; the topic name selects the template. */
@Component
public class DomainEventsListener {

    private final NotificationService notificationService;

    public DomainEventsListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = "#{'${app.notification.topics}'.split(',')}")
    public void onEvent(ConsumerRecord<String, String> record) {
        notificationService.handle(record.topic(), record.value());
    }
}
