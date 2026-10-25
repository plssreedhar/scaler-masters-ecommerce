package com.scaler.ecom.user.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic userRegisteredTopic(@Value("${app.kafka.topics.user-registered}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic passwordResetRequestedTopic(@Value("${app.kafka.topics.password-reset-requested}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
