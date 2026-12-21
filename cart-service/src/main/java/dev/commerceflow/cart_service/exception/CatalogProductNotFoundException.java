package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class CatalogProductNotFoundException extends CartDomainException {

    public CatalogProductNotFoundException(UUID productId) {
        super(
                HttpStatus.NOT_FOUND,
                "PRODUCT_NOT_FOUND",
                "The requested product was not found in the Catalog Service."
        );
    }
}