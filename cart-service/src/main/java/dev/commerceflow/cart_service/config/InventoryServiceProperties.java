package dev.commerceflow.cart_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "inventory-service")
public record InventoryServiceProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout
) {
}