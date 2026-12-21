package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

public class EmptyCartCannotBeCompletedException
        extends CartDomainException {

    public EmptyCartCannotBeCompletedException() {
        super(
                HttpStatus.CONFLICT,
                "EMPTY_CART_CANNOT_BE_COMPLETED",
                "An empty cart cannot be completed."
        );
    }
}