package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class EmptyCartCannotBeCompletedException
        extends RuntimeException {

    public EmptyCartCannotBeCompletedException() {
        super("An empty cart cannot be completed");
    }
}