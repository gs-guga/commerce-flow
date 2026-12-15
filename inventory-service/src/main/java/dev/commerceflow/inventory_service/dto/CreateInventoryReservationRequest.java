package dev.commerceflow.inventory_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateInventoryReservationRequest(
        @NotNull
        @Positive
        Long quantity
) {
}
