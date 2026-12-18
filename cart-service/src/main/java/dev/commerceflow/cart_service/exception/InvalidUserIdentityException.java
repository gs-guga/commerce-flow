package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidUserIdentityException extends RuntimeException {

    public InvalidUserIdentityException() {
        super("JWT does not contain a valid userId claim");
    }
}