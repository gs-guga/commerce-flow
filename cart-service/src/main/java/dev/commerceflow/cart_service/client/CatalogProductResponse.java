package dev.commerceflow.cart_service.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogProductResponse(
        UUID id,
        String sku,
        String name,
        BigDecimal price,
        Boolean active
) {
}