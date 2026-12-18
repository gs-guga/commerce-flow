package dev.commerceflow.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.UUID;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class CatalogProductNotFoundException extends RuntimeException {

    public CatalogProductNotFoundException(UUID productId) {
        super("Product not found in Catalog Service: " + productId);
    }
}
