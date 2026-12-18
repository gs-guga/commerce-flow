package dev.commerceflow.cart_service.dto;

import java.time.Instant;
import java.util.UUID;

public record CartItemResponse(
        UUID id,
        UUID productId,
        int quantity,
        Instant createdAt,
        Instant updatedAt
) {
}