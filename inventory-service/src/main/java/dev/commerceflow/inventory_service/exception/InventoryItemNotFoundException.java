package dev.commerceflow.inventory_service.exception;

import java.util.UUID;

public class InventoryItemNotFoundException extends RuntimeException {

    public InventoryItemNotFoundException(UUID productId) {
        super("Inventory item not found for productId: " + productId);
    }
}
