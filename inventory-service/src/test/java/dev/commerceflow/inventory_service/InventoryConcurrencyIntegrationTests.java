package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.dto.CreateInventoryMovementRequest;
import dev.commerceflow.inventory_service.dto.CreateInventoryReservationRequest;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryMovementRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import dev.commerceflow.inventory_service.service.InventoryService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import dev.commerceflow.inventory_service.client.CatalogProductClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class InventoryConcurrencyIntegrationTests {

    @MockitoBean
    private CatalogProductClient catalogProductClient;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private InventoryReservationRepository inventoryReservationRepository;

    private UUID productId;

    @AfterEach
    void cleanUp() {
        if (productId == null) {
            return;
        }

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            inventoryReservationRepository.deleteAllByProductId(productId);
            inventoryMovementRepository.deleteAllByProductId(productId);

            inventoryItemRepository.findByProductId(productId)
                    .ifPresent(inventoryItemRepository::delete);
        });
    }

    @Test
    void shouldPreventConcurrentReservationsFromOversellingLastUnit()
            throws Exception {

        createInventoryItem(1);

        Callable<Boolean> reservationAttempt = () -> {
            try {
                inventoryService.createReservation(
                        productId,
                        new CreateInventoryReservationRequest(1L),
                        UUID.randomUUID().toString()
                );

                return true;
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode().value() == 409) {
                    return false;
                }

                throw exception;
            }
        };

        List<Boolean> results = executeConcurrently(
                reservationAttempt,
                reservationAttempt
        );

        long successfulReservations = results.stream()
                .filter(Boolean::booleanValue)
                .count();

        assertEquals(1, successfulReservations);

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        assertEquals(1L, item.getQuantityOnHand());
        assertEquals(1L, item.getQuantityReserved());
        assertEquals(0L, item.getQuantityAvailable());
    }

    @Test
    void shouldNotDuplicateMovementWhenSameKeyIsUsedConcurrently()
            throws Exception {

        createInventoryItem(0);

        String idempotencyKey = UUID.randomUUID().toString();

        CreateInventoryMovementRequest request =
                new CreateInventoryMovementRequest(
                        InventoryMovementType.ENTRY,
                        5L,
                        "Concurrent restock",
                        null
                );

        var results = executeConcurrently(
                () -> inventoryService.createMovement(
                        productId,
                        request,
                        idempotencyKey
                ),
                () -> inventoryService.createMovement(
                        productId,
                        request,
                        idempotencyKey
                )
        );

        assertEquals(results.get(0).id(), results.get(1).id());

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        assertEquals(5L, item.getQuantityOnHand());
        assertEquals(0L, item.getQuantityReserved());
    }

    @Test
    void shouldRejectDifferentPayloadWithSameIdempotencyKey() {

        createInventoryItem(0);

        String idempotencyKey = UUID.randomUUID().toString();

        inventoryService.createMovement(
                productId,
                new CreateInventoryMovementRequest(
                        InventoryMovementType.ENTRY,
                        5L,
                        "Restock",
                        null
                ),
                idempotencyKey
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.createMovement(
                        productId,
                        new CreateInventoryMovementRequest(
                                InventoryMovementType.ENTRY,
                                8L,
                                "Different restock",
                                null
                        ),
                        idempotencyKey
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        assertEquals(5L, item.getQuantityOnHand());
    }

    @Test
    void shouldNotDuplicateReservationWhenSameKeyIsUsedConcurrently()
            throws Exception {

        createInventoryItem(1);

        String idempotencyKey = UUID.randomUUID().toString();

        CreateInventoryReservationRequest request =
                new CreateInventoryReservationRequest(1L);

        var results = executeConcurrently(
                () -> inventoryService.createReservation(
                        productId,
                        request,
                        idempotencyKey
                ),
                () -> inventoryService.createReservation(
                        productId,
                        request,
                        idempotencyKey
                )
        );

        assertEquals(results.get(0).id(), results.get(1).id());

        InventoryItem item = inventoryItemRepository
                .findByProductId(productId)
                .orElseThrow();

        assertEquals(1L, item.getQuantityOnHand());
        assertEquals(1L, item.getQuantityReserved());
        assertEquals(0L, item.getQuantityAvailable());
    }

    private void createInventoryItem(long quantity) {
        productId = UUID.randomUUID();

        inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, quantity, 0)
        );
    }

    private <T> List<T> executeConcurrently(
            Callable<T> first,
            Callable<T> second
    ) throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<T> firstFuture = executor.submit(
                    gatedTask(first, ready, start)
            );

            Future<T> secondFuture = executor.submit(
                    gatedTask(second, ready, start)
            );

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both operations should be ready"
            );

            start.countDown();

            return List.of(
                    firstFuture.get(20, TimeUnit.SECONDS),
                    secondFuture.get(20, TimeUnit.SECONDS)
            );
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private <T> Callable<T> gatedTask(
            Callable<T> operation,
            CountDownLatch ready,
            CountDownLatch start
    ) {
        return () -> {
            ready.countDown();

            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Concurrent operation timed out waiting to start"
                );
            }

            return operation.call();
        };
    }
}
