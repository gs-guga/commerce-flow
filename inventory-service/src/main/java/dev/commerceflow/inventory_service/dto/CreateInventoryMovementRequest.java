package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateInventoryMovementRequest(

        @NotNull
        InventoryMovementType type,

        @NotNull
        @Positive
        Long quantity,

        @NotBlank
        @Size(max = 255)
        String reason,

        InventoryAdjustmentDirection adjustmentDirection

) {
}