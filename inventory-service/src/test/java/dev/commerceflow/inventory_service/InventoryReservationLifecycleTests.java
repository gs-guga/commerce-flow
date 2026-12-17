package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InventoryReservationLifecycleTests {

    @Test
    void shouldExpireReservationWhenDeadlineIsReached() {
        UUID productId = UUID.randomUUID();

        Instant now = Instant.now();

        InventoryReservation reservation =
                new InventoryReservation(
                        productId,
                        3,
                        UUID.randomUUID().toString(),
                        now.minusSeconds(1)
                );

        assertTrue(reservation.expire(now));

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                reservation.getStatus()
        );
    }

    @Test
    void shouldNotExpireReservationBeforeDeadline() {
        Instant now = Instant.now();

        InventoryReservation reservation =
                new InventoryReservation(
                        UUID.randomUUID(),
                        3,
                        UUID.randomUUID().toString(),
                        now.plusSeconds(60)
                );

        assertFalse(reservation.expire(now));

        assertEquals(
                InventoryReservationStatus.ACTIVE,
                reservation.getStatus()
        );
    }

    @Test
    void shouldNotExpireReservationMoreThanOnce() {
        Instant now = Instant.now();

        InventoryReservation reservation =
                new InventoryReservation(
                        UUID.randomUUID(),
                        3,
                        UUID.randomUUID().toString(),
                        now.minusSeconds(1)
                );

        assertTrue(reservation.expire(now));

        assertFalse(reservation.expire(now.plusSeconds(1)));

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                reservation.getStatus()
        );
    }

    @Test
    void shouldNotReleaseReservationAfterExpiration() {
        Instant now = Instant.now();

        InventoryReservation reservation =
                new InventoryReservation(
                        UUID.randomUUID(),
                        3,
                        UUID.randomUUID().toString(),
                        now.minusSeconds(1)
                );

        assertTrue(reservation.expire(now));

        assertFalse(reservation.release());

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                reservation.getStatus()
        );
    }

    @Test
    void shouldReleaseActiveReservationBeforeExpiration() {
        Instant now = Instant.now();

        InventoryReservation reservation =
                new InventoryReservation(
                        UUID.randomUUID(),
                        3,
                        UUID.randomUUID().toString(),
                        now.plusSeconds(60)
                );

        assertTrue(reservation.release());

        assertEquals(
                InventoryReservationStatus.RELEASED,
                reservation.getStatus()
        );

        assertFalse(reservation.expire(now.plusSeconds(120)));
    }

}