package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class CartQuantityLimitExceededException extends RuntimeException {

    public CartQuantityLimitExceededException() {
        super("Cart item quantity exceeds the supported limit");
    }
}