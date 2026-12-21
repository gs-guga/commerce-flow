package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

public class CartQuantityLimitExceededException
        extends CartDomainException {

    public CartQuantityLimitExceededException() {
        super(
                HttpStatus.CONFLICT,
                "CART_QUANTITY_LIMIT_EXCEEDED",
                "The requested cart quantity exceeds the supported limit."
        );
    }
}