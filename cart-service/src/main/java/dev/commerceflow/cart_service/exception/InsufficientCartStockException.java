package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

public class InsufficientCartStockException
        extends ResponseStatusException {

    public InsufficientCartStockException(
            UUID productId,
            long requestedQuantity,
            long availableQuantity
    ) {
        super(
                HttpStatus.CONFLICT,
                "Insufficient stock for product " + productId
                        + ". Requested quantity: " + requestedQuantity
                        + ". Available quantity: " + availableQuantity + "."
        );
    }
}