package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateInventoryMovementRequest(

        @NotNull(message = "Movement type is required")
        InventoryMovementType type,

        @NotNull(message = "Movement quantity is required")
        @Positive(message = "Movement quantity must be positive")
        Long quantity,

        @NotBlank(message = "Movement reason is required")
        @Size(max = 255, message = "Reason must have at most 255 characters")
        String reason,

        InventoryAdjustmentDirection adjustmentDirection

) {

        @AssertTrue(message = "Adjustment direction is required only for ADJUSTMENT movements")
        public boolean isAdjustmentDirectionConsistent() {
                if (type == null) {
                        return true;
                }

                return type == InventoryMovementType.ADJUSTMENT
                        ? adjustmentDirection != null
                        : adjustmentDirection == null;
        }
}