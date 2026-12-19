package dev.commerceflow.cart_service.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryAvailabilityResponse(
        UUID productId,
        Long quantityAvailable
) {
}