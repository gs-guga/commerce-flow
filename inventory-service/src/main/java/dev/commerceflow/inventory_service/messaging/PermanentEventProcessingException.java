package dev.commerceflow.inventory_service.messaging;

public class PermanentEventProcessingException extends RuntimeException {

    public PermanentEventProcessingException(String message) {
        super(message);
    }

    public PermanentEventProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}