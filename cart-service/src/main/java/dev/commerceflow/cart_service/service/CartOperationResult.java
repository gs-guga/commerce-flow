package dev.commerceflow.cart_service.service;

import dev.commerceflow.cart_service.dto.CartResponse;

public record CartOperationResult(
        CartResponse cart,
        boolean created
) {
}
