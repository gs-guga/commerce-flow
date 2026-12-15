package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;

import java.time.Instant;
import java.util.UUID;

public record InventoryReservationResponse(
        UUID id,
        UUID productId,
        long quantity,
        InventoryReservationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}