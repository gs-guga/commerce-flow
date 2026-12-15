package dev.commerceflow.inventory_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.UUID;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class InventoryReservationNotFoundException extends RuntimeException {

    public InventoryReservationNotFoundException(UUID reservationId) {
        super("Inventory reservation not found: " + reservationId);
    }
}
