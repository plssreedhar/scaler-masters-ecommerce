package com.scaler.ecom.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Downstream base URLs (env-overridable for Docker/AWS) and the per-route response timeout. */
@ConfigurationProperties(prefix = "app.routes")
public record RoutesProperties(String userService, String productService, String orderService, String paymentService,
                               Duration responseTimeout) {
}
