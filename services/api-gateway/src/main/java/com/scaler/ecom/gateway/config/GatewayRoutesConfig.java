package com.scaler.ecom.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.support.RouteMetadataUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Path-based routing — clients only ever talk to :8080.
 * Authentication is NOT terminated here: each service verifies the JWT itself (defence in depth), the gateway
 * just forwards the Authorization header. Edge rate limiting / JWT pre-check are documented improvements.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder, RoutesProperties p) {
        long timeoutMs = p.responseTimeout().toMillis();
        return builder.routes()
                .route("user-service", r -> r.path("/api/v1/auth/**", "/api/v1/users/**")
                        .metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, timeoutMs)
                        .uri(p.userService()))
                .route("product-service", r -> r.path("/api/v1/products/**", "/api/v1/categories/**",
                                "/api/v1/products", "/api/v1/categories")
                        .metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, timeoutMs)
                        .uri(p.productService()))
                .route("order-service", r -> r.path("/api/v1/cart/**", "/api/v1/orders/**", "/api/v1/cart",
                                "/api/v1/orders")
                        .metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, timeoutMs)
                        .uri(p.orderService()))
                .route("payment-service", r -> r.path("/api/v1/payments/**")
                        .metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, timeoutMs)
                        .uri(p.paymentService()))
                .build();
    }

    @Bean
    CorsWebFilter corsWebFilter(@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(allowedOrigins);
        cors.setAllowedMethods(List.of(HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(), HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key", "X-Request-Id"));
        cors.setExposedHeaders(List.of("X-Request-Id", "Idempotent-Replayed"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return new CorsWebFilter(source);
    }
}
