package dev.commerceflow.inventory_service.exception;

public class InsufficientInventoryException extends RuntimeException {

    public InsufficientInventoryException() {
        super("Insufficient available inventory.");
    }
}