package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.entity.OutboxEvent;
import dev.commerceflow.inventory_service.repository.OutboxEventRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
public class ApplicationInventoryDomainEventRecorder
        implements InventoryDomainEventRecorder {

    private static final String PRODUCER = "inventory-service";

    private static final String AGGREGATE_TYPE =
            "InventoryReservation";

    private static final int EVENT_VERSION = 1;

    private final OutboxEventRepository outboxEventRepository;

    private final JsonMapper jsonMapper;

    public ApplicationInventoryDomainEventRecorder(
            OutboxEventRepository outboxEventRepository,
            JsonMapper jsonMapper
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reservationCreated(
            InventoryReservation reservation
    ) {

        var payload = new InventoryEventPayloads.Reserved(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt()
        );

        record(
                "inventory.reserved",
                reservation,
                payload,
                reservation.getCreatedAt()
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reservationReleased(
            InventoryReservation reservation
    ) {

        var payload = new InventoryEventPayloads.Released(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getUpdatedAt()
        );

        record(
                "inventory.released",
                reservation,
                payload,
                reservation.getUpdatedAt()
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reservationExpired(
            InventoryReservation reservation
    ) {

        var payload = new InventoryEventPayloads.Expired(
                reservation.getId(),
                null,
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt()
        );

        record(
                "inventory.reservation.expired",
                reservation,
                payload,
                Instant.now()
        );
    }

    private void record(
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

        String serializedEvent;

        try {
            serializedEvent = jsonMapper.writeValueAsString(event);

        } catch (JacksonException exception) {

            throw new IllegalStateException(
                    "Could not serialize Inventory domain event for outbox",
                    exception
            );
        }

        OutboxEvent outboxEvent = new OutboxEvent(
                event.eventId(),
                event.eventType(),
                event.eventVersion(),
                event.producer(),
                event.aggregateType(),
                event.aggregateId(),
                event.aggregateVersion(),
                event.correlationId(),
                event.occurredAt(),
                serializedEvent
        );

        outboxEventRepository.save(outboxEvent);
    }
}