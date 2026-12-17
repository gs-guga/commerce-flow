package dev.commerceflow.inventory_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

@Schema(description = "Request for creating an inventory item.")
public record CreateInventoryItemRequest(

        @Schema(
                description = "Product UUID from Catalog Service.",
                example = "7510b111-d8e4-46e9-b530-6c0c9ea844b6"
        )
        @NotNull(message = "Product ID is required")
        UUID productId,

        @Schema(
                description = "Initial physical stock quantity.",
                example = "100",
                minimum = "0"
        )
        @NotNull(message = "Initial quantity is required")
        @PositiveOrZero(message = "Initial quantity cannot be negative")
        Long quantityOnHand

) {
}