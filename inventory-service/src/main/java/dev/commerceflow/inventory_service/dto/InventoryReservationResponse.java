package dev.commerceflow.inventory_service.dto;

import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Inventory reservation details.")
public record InventoryReservationResponse(

        UUID id,

        UUID productId,

        long quantity,

        @Schema(
                description = "ACTIVE, RELEASED or EXPIRED."
        )
        InventoryReservationStatus status,

        Instant createdAt,

        Instant updatedAt,

        @Schema(
                description = "Date and time when the reservation expires."
        )
        Instant expiresAt

) {
}