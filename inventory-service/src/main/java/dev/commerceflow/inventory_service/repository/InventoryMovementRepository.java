package dev.commerceflow.inventory_service.repository;

import dev.commerceflow.inventory_service.entity.InventoryMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    Page<InventoryMovement> findByProductIdOrderByCreatedAtDesc(
            UUID productId,
            Pageable pageable
    );
}
