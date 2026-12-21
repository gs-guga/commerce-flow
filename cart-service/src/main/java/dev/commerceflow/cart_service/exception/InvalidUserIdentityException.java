package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

public class InvalidUserIdentityException extends CartDomainException {

    public InvalidUserIdentityException() {
        super(
                HttpStatus.UNAUTHORIZED,
                "INVALID_USER_IDENTITY",
                "The authenticated user identity is invalid."
        );
    }
}