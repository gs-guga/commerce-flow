package dev.commerceflow.inventory_service.messaging;

import java.util.UUID;

public final class CorrelationIdContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private CorrelationIdContext() {
    }

    public static void set(UUID correlationId) {
        CURRENT.set(correlationId);
    }

    public static UUID currentOrNew() {
        UUID correlationId = CURRENT.get();

        return correlationId != null
                ? correlationId
                : UUID.randomUUID();
    }

    public static void clear() {
        CURRENT.remove();
    }
}