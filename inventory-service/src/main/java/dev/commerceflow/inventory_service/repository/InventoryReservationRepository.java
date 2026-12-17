package dev.commerceflow.inventory_service.repository;

import dev.commerceflow.inventory_service.entity.InventoryReservation;
import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryReservationRepository
        extends JpaRepository<InventoryReservation, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reservation
            FROM InventoryReservation reservation
            WHERE reservation.id = :reservationId
            """)
    Optional<InventoryReservation> findByIdForUpdate(
            @Param("reservationId") UUID reservationId
    );

    Optional<InventoryReservation> findByProductIdAndIdempotencyKey(
            UUID productId,
            String idempotencyKey
    );

    @Query("""
            SELECT reservation.id
            FROM InventoryReservation reservation
            WHERE reservation.status = :status
              AND reservation.expiresAt <= :now
            ORDER BY reservation.expiresAt ASC, reservation.id ASC
            """)
    List<UUID> findExpiredReservationIds(
            @Param("status") InventoryReservationStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    void deleteAllByProductId(UUID productId);
}
