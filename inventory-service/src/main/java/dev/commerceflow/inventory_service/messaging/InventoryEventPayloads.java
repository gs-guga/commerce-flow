package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;

import java.time.Instant;
import java.util.UUID;

public final class InventoryEventPayloads {

    private InventoryEventPayloads() {
    }

    public record Reserved(
            UUID reservationId,
            UUID orderId,
            UUID productId,
            long quantity,
            InventoryReservationStatus status,
            Instant expiresAt
    ) {
    }

    public record Released(
            UUID reservationId,
            UUID orderId,
            UUID productId,
            long quantity,
            InventoryReservationStatus status,
            Instant releasedAt
    ) {
    }

    public record Expired(
            UUID reservationId,
            UUID orderId,
            UUID productId,
            long quantity,
            InventoryReservationStatus status,
            Instant expiresAt
    ) {
    }
}
