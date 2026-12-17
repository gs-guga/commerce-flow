package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.client.CatalogProductClient;
import dev.commerceflow.inventory_service.dto.CreateInventoryReservationRequest;
import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import dev.commerceflow.inventory_service.exception.InventoryReservationNotFoundException;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryMovementRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import dev.commerceflow.inventory_service.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryReservationServiceTests {

    @Mock
    private CatalogProductClient catalogProductClient;

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @Mock
    private InventoryReservationRepository inventoryReservationRepository;

    @InjectMocks
    private InventoryService inventoryService;

    @Test
    void shouldCreateReservationAndMoveQuantityToReserved() {
        UUID productId = UUID.randomUUID();

        InventoryItem item = new InventoryItem(productId, 10, 2);

        when(inventoryItemRepository.findByProductIdForUpdate(productId))
                .thenReturn(Optional.of(item));

        when(inventoryItemRepository.saveAndFlush(item))
                .thenReturn(item);

        when(inventoryReservationRepository.saveAndFlush(any(InventoryReservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = inventoryService.createReservation(
                productId,
                new CreateInventoryReservationRequest(5L)
        );

        assertEquals(10, item.getQuantityOnHand());
        assertEquals(7, item.getQuantityReserved());
        assertEquals(3, item.getQuantityAvailable());
        assertEquals(InventoryReservationStatus.ACTIVE, response.status());
        assertEquals(5, response.quantity());

        verify(inventoryItemRepository).saveAndFlush(item);
        verify(inventoryReservationRepository)
                .saveAndFlush(any(InventoryReservation.class));
    }

    @Test
    void shouldRejectReservationWhenAvailableQuantityIsInsufficient() {
        UUID productId = UUID.randomUUID();

        InventoryItem item = new InventoryItem(productId, 10, 2);

        when(inventoryItemRepository.findByProductIdForUpdate(productId))
                .thenReturn(Optional.of(item));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.createReservation(
                        productId,
                        new CreateInventoryReservationRequest(9L)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(10, item.getQuantityOnHand());
        assertEquals(2, item.getQuantityReserved());

        verify(inventoryReservationRepository, times(2))
                .findByProductIdAndIdempotencyKey(any(), any());
    }

    @Test
    void shouldReleaseReservationAndReturnQuantityToAvailable() {
        UUID productId = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();

        InventoryItem item = new InventoryItem(productId, 10, 6);
        InventoryReservation reservation =
                new InventoryReservation(productId, 4);

        when(inventoryReservationRepository.findByIdForUpdate(reservationId))
                .thenReturn(Optional.of(reservation));

        when(inventoryItemRepository.findByProductIdForUpdate(productId))
                .thenReturn(Optional.of(item));

        when(inventoryItemRepository.saveAndFlush(item))
                .thenReturn(item);

        when(inventoryReservationRepository.saveAndFlush(reservation))
                .thenReturn(reservation);

        var response = inventoryService.releaseReservation(reservationId);

        assertEquals(10, item.getQuantityOnHand());
        assertEquals(2, item.getQuantityReserved());
        assertEquals(8, item.getQuantityAvailable());
        assertEquals(InventoryReservationStatus.RELEASED, response.status());

        verify(inventoryItemRepository).saveAndFlush(item);
        verify(inventoryReservationRepository).saveAndFlush(reservation);
    }

    @Test
    void shouldNotChangeInventoryWhenReservationIsReleasedAgain() {
        UUID productId = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();

        InventoryReservation reservation =
                new InventoryReservation(productId, 4);

        reservation.release();

        when(inventoryReservationRepository.findByIdForUpdate(reservationId))
                .thenReturn(Optional.of(reservation));

        var response = inventoryService.releaseReservation(reservationId);

        assertEquals(InventoryReservationStatus.RELEASED, response.status());

        verifyNoInteractions(
                inventoryItemRepository,
                inventoryMovementRepository
        );
    }

    @Test
    void shouldThrowWhenReservationDoesNotExist() {
        UUID reservationId = UUID.randomUUID();

        when(inventoryReservationRepository.findByIdForUpdate(reservationId))
                .thenReturn(Optional.empty());

        assertThrows(
                InventoryReservationNotFoundException.class,
                () -> inventoryService.releaseReservation(reservationId)
        );

        verifyNoInteractions(
                inventoryItemRepository,
                inventoryMovementRepository
        );
    }
}
