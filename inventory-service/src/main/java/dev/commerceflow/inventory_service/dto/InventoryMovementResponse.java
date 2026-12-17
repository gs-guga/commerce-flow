package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Recorded stock movement.")
public record InventoryMovementResponse(

        UUID id,

        UUID productId,

        InventoryMovementType type,

        InventoryAdjustmentDirection adjustmentDirection,

        long quantity,

        @Schema(description = "Stock before the movement.")
        long quantityBefore,

        @Schema(description = "Stock after the movement.")
        long quantityAfter,

        String reason,

        Instant createdAt

) {
}
