package dev.commerceflow.inventory_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "catalog-service")
public record CatalogServiceProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout
) {
}
