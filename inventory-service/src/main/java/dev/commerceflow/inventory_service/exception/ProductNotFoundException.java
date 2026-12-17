package dev.commerceflow.inventory_service.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException() {
        super("Product was not found in Catalog Service.");
    }
}