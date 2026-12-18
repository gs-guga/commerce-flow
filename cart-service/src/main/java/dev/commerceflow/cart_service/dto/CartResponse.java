package dev.commerceflow.cart_service.dto;

import dev.commerceflow.cart_service.enums.CartStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        UUID userId,
        CartStatus status,
        List<CartItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {

    public CartResponse {
        items = List.copyOf(items);
    }
}