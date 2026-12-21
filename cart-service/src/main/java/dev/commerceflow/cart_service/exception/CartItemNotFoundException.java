package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

public class CartItemNotFoundException extends CartDomainException {

    public CartItemNotFoundException() {
        super(
                HttpStatus.NOT_FOUND,
                "CART_ITEM_NOT_FOUND",
                "The requested item was not found in the active cart."
        );
    }
}