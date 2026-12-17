package dev.commerceflow.inventory_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Current inventory state for a product.")
public record InventoryItemResponse(

        @Schema(description = "Inventory record UUID.")
        UUID id,

        @Schema(description = "Catalog product UUID.")
        UUID productId,

        @Schema(description = "Physical quantity on hand.")
        long quantityOnHand,

        @Schema(description = "Quantity currently reserved.")
        long quantityReserved,

        @Schema(description = "Quantity available for reservation or sale.")
        long quantityAvailable,

        @Schema(description = "Creation timestamp.")
        Instant createdAt,

        @Schema(description = "Last update timestamp.")
        Instant updatedAt

) {
}
