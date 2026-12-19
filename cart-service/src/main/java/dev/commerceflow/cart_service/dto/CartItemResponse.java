package dev.commerceflow.cart_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CartItemResponse(
        UUID id,
        UUID productId,
        String productSku,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        Long lastKnownQuantityAvailable,
        Instant inventoryCheckedAt,
        Instant createdAt,
        Instant updatedAt
) {
}