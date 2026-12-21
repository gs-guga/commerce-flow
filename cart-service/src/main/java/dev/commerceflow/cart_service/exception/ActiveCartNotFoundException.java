package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

public class ActiveCartNotFoundException extends CartDomainException {

    public ActiveCartNotFoundException() {
        super(
                HttpStatus.NOT_FOUND,
                "ACTIVE_CART_NOT_FOUND",
                "No active cart was found for the authenticated user."
        );
    }
}