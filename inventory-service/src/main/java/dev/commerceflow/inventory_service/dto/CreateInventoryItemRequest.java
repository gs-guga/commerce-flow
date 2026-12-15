package dev.commerceflow.inventory_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

public record CreateInventoryItemRequest(
        @NotNull UUID productId,
        @NotNull @PositiveOrZero Long quantityOnHand
) {
}