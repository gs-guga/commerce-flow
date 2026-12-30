package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.entity.InventoryReservation;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ApplicationInventoryDomainEventRecorder
        implements InventoryDomainEventRecorder {

    private static final String PRODUCER = "inventory-service";
    private static final String AGGREGATE_TYPE = "InventoryReservation";
    private static final int EVENT_VERSION = 1;

    private final ApplicationEventPublisher applicationEventPublisher;

    public ApplicationInventoryDomainEventRecorder(
            ApplicationEventPublisher applicationEventPublisher
    ) {
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Override
    public void reservationCreated(InventoryReservation reservation) {

        var payload = new InventoryEventPayloads.Reserved(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt()
        );

        publish(
                "inventory.reserved",
                reservation,
                payload,
                reservation.getCreatedAt()
        );
    }

    @Override
    public void reservationReleased(InventoryReservation reservation) {

        var payload = new InventoryEventPayloads.Released(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getUpdatedAt()
        );

        publish(
                "inventory.released",
                reservation,
                payload,
                reservation.getUpdatedAt()
        );
    }

    @Override
    public void reservationExpired(InventoryReservation reservation) {

        var payload = new InventoryEventPayloads.Expired(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt()
        );

        publish(
                "inventory.reservation.expired",
                reservation,
                payload,
                Instant.now()
        );
    }

    private void publish(
            String eventType,
            InventoryReservation reservation,
            Object payload,
            Instant occurredAt
    ) {

        DomainEvent<Object> event = new DomainEvent<>(
                UUID.randomUUID(),
                eventType,
                EVENT_VERSION,
                occurredAt != null ? occurredAt : Instant.now(),
                PRODUCER,
                AGGREGATE_TYPE,
                reservation.getId(),
                reservation.getVersion(),
                CorrelationIdContext.currentOrNew(),
                null,
                payload
        );

        applicationEventPublisher.publishEvent(
                new DomainEventPublicationRequested(event)
        );
    }
}