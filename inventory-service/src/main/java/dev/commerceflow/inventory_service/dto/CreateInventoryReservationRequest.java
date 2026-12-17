package dev.commerceflow.inventory_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Request for reserving inventory.")
public record CreateInventoryReservationRequest(

        @Schema(
                description = "Quantity to reserve.",
                example = "3",
                minimum = "1"
        )
        @NotNull(message = "Reservation quantity is required")
        @Positive(message = "Reservation quantity must be positive")
        Long quantity

) {
}