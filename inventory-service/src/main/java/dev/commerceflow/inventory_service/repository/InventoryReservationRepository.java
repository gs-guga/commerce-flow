package dev.commerceflow.inventory_service.repository;

import dev.commerceflow.inventory_service.entity.InventoryReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    void deleteAllByProductId(UUID productId);
}
