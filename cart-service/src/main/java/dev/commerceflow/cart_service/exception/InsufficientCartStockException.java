package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class InsufficientCartStockException extends CartDomainException {

    public InsufficientCartStockException(
            UUID productId,
            long requestedQuantity,
            long availableQuantity
    ) {
        super(
                HttpStatus.CONFLICT,
                "INSUFFICIENT_CART_STOCK",
                "The requested quantity exceeds the available stock."
        );
    }
}