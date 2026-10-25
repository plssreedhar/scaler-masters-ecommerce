package com.scaler.ecom.order.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.web.client.RestClient;

import java.time.Clock;

@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Shared HTTP client for calls to other services, with connect/read timeouts so a slow dependency can't hang checkout. */
    @Bean
    RestClient.Builder serviceRestClientBuilder(ServicesProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.connectTimeout());
        factory.setReadTimeout(props.readTimeout());
        return RestClient.builder().requestFactory(factory);
    }

    @Bean
    NewTopic orderCreatedTopic(@Value("${app.kafka.topics.order-created}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic orderCancelledTopic(@Value("${app.kafka.topics.order-cancelled}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic paymentCompletedTopic(@Value("${app.kafka.topics.payment-completed}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic paymentFailedTopic(@Value("${app.kafka.topics.payment-failed}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
