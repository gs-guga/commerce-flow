package dev.commerceflow.inventory_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateInventoryReservationRequest(

        @NotNull(message = "Reservation quantity is required")
        @Positive(message = "Reservation quantity must be positive")
        Long quantity

) {
}