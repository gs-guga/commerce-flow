package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.OutboxEvent;
import dev.commerceflow.inventory_service.enums.OutboxStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OutboxEventTests {

    @Test
    void shouldCreateEventAsPending() {

        OutboxEvent event = createEvent();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(0, event.getAttempts());
        assertEquals(0, event.getAggregateVersion());

        assertNotNull(event.getId());
        assertNotNull(event.getEventId());
        assertNotNull(event.getCreatedAt());
        assertNotNull(event.getNextAttemptAt());
    }

    @Test
    void shouldClaimPendingEventAndSetLease() {

        Instant now = Instant.now();

        OutboxEvent event = createEvent();

        event.claim(now, Duration.ofMinutes(10));

        assertEquals(OutboxStatus.PROCESSING, event.getStatus());

        assertEquals(
                now.plus(Duration.ofMinutes(10)),
                event.getLockedUntil()
        );
    }

    @Test
    void shouldReturnFailedEventToPendingWithNextAttempt() {

        Instant now = Instant.now();

        OutboxEvent event = createEvent();

        event.claim(now, Duration.ofMinutes(10));

        event.scheduleRetry(
                now,
                Duration.ofSeconds(5),
                "RabbitMQ unavailable"
        );

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getAttempts());

        assertEquals(
                now.plusSeconds(5),
                event.getNextAttemptAt()
        );

        assertEquals("RabbitMQ unavailable", event.getLastError());

        assertNull(event.getLockedUntil());
    }

    @Test
    void shouldMarkEventAsPublishedAndClearFailureInformation() {

        Instant now = Instant.now();

        OutboxEvent event = createEvent();

        event.claim(now, Duration.ofMinutes(10));

        event.scheduleRetry(
                now,
                Duration.ofSeconds(5),
                "First publication failed"
        );

        Instant publishedAt = now.plusSeconds(10);

        event.markPublished(publishedAt);

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertEquals(publishedAt, event.getPublishedAt());

        assertNull(event.getLockedUntil());
        assertNull(event.getLastError());
    }

    @Test
    void shouldNotReopenAlreadyPublishedEvent() {

        Instant now = Instant.now();

        OutboxEvent event = createEvent();

        event.claim(now, Duration.ofMinutes(10));
        event.markPublished(now.plusSeconds(1));

        event.scheduleRetry(
                now.plusSeconds(2),
                Duration.ofSeconds(5),
                "Late failure"
        );

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertEquals(0, event.getAttempts());
    }

    @Test
    void shouldNotClaimAnAlreadyPublishedEvent() {

        OutboxEvent event = createEvent();

        Instant now = Instant.now();

        event.claim(now, Duration.ofMinutes(10));
        event.markPublished(now.plusSeconds(1));

        assertThrows(
                IllegalStateException.class,
                () -> event.claim(
                        now.plusSeconds(2),
                        Duration.ofMinutes(10)
                )
        );
    }

    private OutboxEvent createEvent() {

        return new OutboxEvent(
                UUID.randomUUID(),
                "inventory.reserved",
                1,
                "inventory-service",
                "InventoryReservation",
                UUID.randomUUID(),
                0,
                UUID.randomUUID(),
                Instant.now(),
                """
                {"eventType":"inventory.reserved"}
                """
        );
    }
}
