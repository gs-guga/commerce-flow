package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;

import java.time.Instant;
import java.util.UUID;

public record InventoryMovementResponse(
        UUID id,
        UUID productId,
        InventoryMovementType type,
        InventoryAdjustmentDirection adjustmentDirection,
        long quantity,
        long quantityBefore,
        long quantityAfter,
        String reason,
        Instant createdAt
) {
}
