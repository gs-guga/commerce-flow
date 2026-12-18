package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ActiveCartNotFoundException extends RuntimeException {

    public ActiveCartNotFoundException() {
        super("No active cart found for the authenticated user");
    }
}