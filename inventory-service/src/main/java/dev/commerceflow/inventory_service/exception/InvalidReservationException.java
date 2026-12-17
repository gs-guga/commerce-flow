package dev.commerceflow.inventory_service.exception;

public class InvalidReservationException extends RuntimeException {

    public InvalidReservationException() {
        super("Reservation state is invalid.");
    }
}