package dev.commerceflow.inventory_service.service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import dev.commerceflow.inventory_service.exception.InventoryItemNotFoundException;
import dev.commerceflow.inventory_service.exception.InvalidReservationException;
import dev.commerceflow.inventory_service.messaging.InventoryDomainEventRecorder;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import dev.commerceflow.inventory_service.repository.InventoryReservationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class InventoryReservationExpirationService {

    private final InventoryReservationRepository reservationRepository;

    private final InventoryItemRepository inventoryItemRepository;

    private final InventoryDomainEventRecorder domainEventRecorder;

    @Value("${inventory.reservations.expiration.batch-size:100}")
    private int batchSize = 100;

    @Autowired
    public InventoryReservationExpirationService(
            InventoryReservationRepository reservationRepository,
            InventoryItemRepository inventoryItemRepository,
            InventoryDomainEventRecorder domainEventRecorder
    ) {
        this.reservationRepository = reservationRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.domainEventRecorder = domainEventRecorder != null
                ? domainEventRecorder
                : InventoryDomainEventRecorder.noOp();
    }

    public InventoryReservationExpirationService(
            InventoryReservationRepository reservationRepository,
            InventoryItemRepository inventoryItemRepository
    ) {
        this(
                reservationRepository,
                inventoryItemRepository,
                InventoryDomainEventRecorder.noOp()
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findExpiredReservationIds(
            Instant now,
            int batchSize
    ) {
        return reservationRepository.findExpiredReservationIds(
                InventoryReservationStatus.ACTIVE,
                now,
                PageRequest.of(0, Math.max(batchSize, 1))
        );
    }

    @Transactional
    public boolean expireReservation(
            UUID reservationId,
            Instant now
    ) {
        InventoryReservation reservation = reservationRepository
                .findByIdForUpdate(reservationId)
                .orElse(null);

        if (reservation == null) {
            return false;
        }

        /*
         * O bloqueio pessimista impede que liberação manual e
         * expiração automática alterem a mesma reserva simultaneamente.
         */
        if (!reservation.expire(now)) {
            return false;
        }

        /*
         * A reserva é bloqueada primeiro e o estoque depois.
         * A liberação manual utiliza a mesma ordem.
         */
        InventoryItem inventoryItem =
                inventoryItemRepository.findByProductIdForUpdate(
                        reservation.getProductId()
                ).orElseThrow(() ->
                        new InventoryItemNotFoundException(
                                reservation.getProductId()
                        )
                );

        long quantityReserved = inventoryItem.getQuantityReserved();
        long reservationQuantity = reservation.getQuantity();

        if (reservationQuantity > quantityReserved) {
            throw new InvalidReservationException();
        }

        long newReservedQuantity =
                quantityReserved - reservationQuantity;

        /*
         * Devolve o saldo reservado à quantidade disponível.
         * O saldo físico não é alterado.
         */
        inventoryItem.updateQuantities(
                inventoryItem.getQuantityOnHand(),
                newReservedQuantity
        );

        inventoryItemRepository.saveAndFlush(inventoryItem);

        InventoryReservation savedReservation =
                reservationRepository.saveAndFlush(reservation);

        /*
         * O evento será publicado somente depois do commit.
         */
        domainEventRecorder.reservationExpired(savedReservation);

        return true;
    }
}