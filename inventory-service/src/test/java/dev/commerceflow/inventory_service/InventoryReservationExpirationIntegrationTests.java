package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import dev.commerceflow.inventory_service.scheduler.InventoryReservationExpirationScheduler;
import dev.commerceflow.inventory_service.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@InventoryIntegrationTest
class InventoryReservationExpirationIntegrationTests {

    @Autowired
    private InventoryReservationExpirationScheduler expirationScheduler;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryReservationRepository inventoryReservationRepository;

    @Test
    void shouldExpireReservationAndRestoreAvailableQuantity() {

        InventoryReservation reservation =
                createReservation(10, 4, Instant.now().minusSeconds(10));

        UUID productId = reservation.getProductId();

        int expiredCount = expirationScheduler.expireDueReservations();

        assertEquals(1, expiredCount);

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        InventoryReservation updatedReservation =
                inventoryReservationRepository.findById(reservation.getId())
                        .orElseThrow();

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(0L, item.getQuantityReserved());
        assertEquals(10L, item.getQuantityAvailable());

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                updatedReservation.getStatus()
        );
    }

    @Test
    void shouldNotExpireReservationBeforeDeadline() {

        InventoryReservation reservation =
                createReservation(10, 4, Instant.now().plusSeconds(600));

        int expiredCount = expirationScheduler.expireDueReservations();

        InventoryItem item = inventoryItemRepository
                .findByProductId(reservation.getProductId())
                .orElseThrow();

        InventoryReservation unchanged =
                inventoryReservationRepository.findById(reservation.getId())
                        .orElseThrow();

        assertEquals(0, expiredCount);

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(4L, item.getQuantityReserved());
        assertEquals(6L, item.getQuantityAvailable());

        assertEquals(
                InventoryReservationStatus.ACTIVE,
                unchanged.getStatus()
        );
    }

    @Test
    void shouldNotExpireOrRestoreQuantityTwice() {

        InventoryReservation reservation =
                createReservation(10, 4, Instant.now().minusSeconds(10));

        int firstExecution =
                expirationScheduler.expireDueReservations();

        int secondExecution =
                expirationScheduler.expireDueReservations();

        InventoryItem item = inventoryItemRepository
                .findByProductId(reservation.getProductId())
                .orElseThrow();

        assertEquals(1, firstExecution);
        assertEquals(0, secondExecution);

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(0L, item.getQuantityReserved());
        assertEquals(10L, item.getQuantityAvailable());
    }

    @Test
    void shouldExpireReservationWhenManualReleaseHappensAfterDeadline() {

        InventoryReservation reservation =
                createReservation(10, 4, Instant.now().minusSeconds(10));

        var response = inventoryService.releaseReservation(reservation.getId());

        InventoryItem item = inventoryItemRepository
                .findByProductId(reservation.getProductId())
                .orElseThrow();

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                response.status()
        );

        assertEquals(0L, item.getQuantityReserved());
        assertEquals(10L, item.getQuantityAvailable());
    }

    @Test
    void shouldPreventDoubleQuantityReleaseWhenExpirationAndReleaseRunConcurrently()
            throws Exception {

        InventoryReservation reservation =
                createReservation(10, 4, Instant.now().minusSeconds(10));

        UUID productId = reservation.getProductId();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Integer> expirationFuture = executor.submit(() -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Expiration operation timed out"
                    );
                }

                return expirationScheduler.expireDueReservations();
            });

            Future<?> releaseFuture = executor.submit(() -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Release operation timed out"
                    );
                }

                return inventoryService.releaseReservation(
                        reservation.getId()
                );
            });

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both operations should be ready"
            );

            start.countDown();

            expirationFuture.get(20, TimeUnit.SECONDS);
            releaseFuture.get(20, TimeUnit.SECONDS);

        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        InventoryReservation updatedReservation =
                inventoryReservationRepository.findById(reservation.getId())
                        .orElseThrow();

        assertEquals(
                InventoryReservationStatus.EXPIRED,
                updatedReservation.getStatus()
        );

        assertEquals(10L, item.getQuantityOnHand());
        assertEquals(0L, item.getQuantityReserved());
        assertEquals(10L, item.getQuantityAvailable());
    }

    private InventoryReservation createReservation(
            long quantityOnHand,
            long quantityReserved,
            Instant expiresAt
    ) {
        UUID productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(
                        productId,
                        quantityOnHand,
                        quantityReserved
                )
        );

        InventoryReservation reservation =
                new InventoryReservation(
                        productId,
                        quantityReserved,
                        UUID.randomUUID().toString(),
                        expiresAt
                );

        return inventoryReservationRepository.saveAndFlush(reservation);
    }
}