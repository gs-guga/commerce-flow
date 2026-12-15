package dev.commerceflow.inventory_service.dto;

import java.time.Instant;
import java.util.UUID;

public record InventoryItemResponse(
        UUID id,
        UUID productId,
        long quantityOnHand,
        long quantityReserved,
        long quantityAvailable,
        Instant createdAt,
        Instant updatedAt
) {
}
