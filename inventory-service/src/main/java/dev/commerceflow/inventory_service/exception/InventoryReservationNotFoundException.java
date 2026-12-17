package dev.commerceflow.inventory_service.exception;

import java.util.UUID;

public class InventoryReservationNotFoundException extends RuntimeException {

    public InventoryReservationNotFoundException(UUID reservationId) {
        super("Inventory reservation not found: " + reservationId);
    }
}