package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Request for registering a stock movement.")
public record CreateInventoryMovementRequest(

        @Schema(
                description = "Movement type.",
                example = "ENTRY"
        )
        @NotNull(message = "Movement type is required")
        InventoryMovementType type,

        @Schema(
                description = "Movement quantity. Must be positive.",
                example = "10",
                minimum = "1"
        )
        @NotNull(message = "Movement quantity is required")
        @Positive(message = "Movement quantity must be positive")
        Long quantity,

        @Schema(
                description = "Reason for registering the movement.",
                example = "Warehouse restock"
        )
        @NotBlank(message = "Movement reason is required")
        @Size(max = 255, message = "Reason must have at most 255 characters")
        String reason,

        @Schema(
                description = "Required for ADJUSTMENT. Must be null for ENTRY and EXIT.",
                example = "INCREASE",
                nullable = true
        )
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