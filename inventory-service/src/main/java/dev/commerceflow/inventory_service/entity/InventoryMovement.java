package dev.commerceflow.inventory_service.entity;

import dev.commerceflow.inventory_service.enums.InventoryAdjustmentDirection;
import dev.commerceflow.inventory_service.enums.InventoryMovementType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "inventory_movements",
        indexes = {
                @Index(
                        name = "idx_inventory_movements_product_created",
                        columnList = "product_id, created_at"
                )
        }
)
public class InventoryMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, updatable = false, length = 20)
    private InventoryMovementType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_direction", updatable = false, length = 20)
    private InventoryAdjustmentDirection adjustmentDirection;

    @Column(nullable = false, updatable = false)
    private long quantity;

    @Column(name = "previous_quantity_on_hand", nullable = false, updatable = false)
    private long previousQuantityOnHand;

    @Column(name = "new_quantity_on_hand", nullable = false, updatable = false)
    private long newQuantityOnHand;

    @Column(nullable = false, updatable = false, length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    protected InventoryMovement() {
    }

    public InventoryMovement(
            UUID productId,
            InventoryMovementType type,
            InventoryAdjustmentDirection adjustmentDirection,
            long quantity,
            long previousQuantityOnHand,
            long newQuantityOnHand,
            String reason
    ) {
        this(
                productId,
                type,
                adjustmentDirection,
                quantity,
                previousQuantityOnHand,
                newQuantityOnHand,
                reason,
                UUID.randomUUID().toString()
        );
    }

    public InventoryMovement(
            UUID productId,
            InventoryMovementType type,
            InventoryAdjustmentDirection adjustmentDirection,
            long quantity,
            long previousQuantityOnHand,
            long newQuantityOnHand,
            String reason,
            String idempotencyKey
    ) {
        this.productId = Objects.requireNonNull(productId);
        this.type = Objects.requireNonNull(type);

        if (quantity <= 0) {
            throw new IllegalArgumentException("Movement quantity must be positive");
        }

        if (previousQuantityOnHand < 0 || newQuantityOnHand < 0) {
            throw new IllegalArgumentException("Inventory quantities cannot be negative");
        }

        if (type == InventoryMovementType.ADJUSTMENT && adjustmentDirection == null) {
            throw new IllegalArgumentException("Adjustment direction is required");
        }

        if (type != InventoryMovementType.ADJUSTMENT && adjustmentDirection != null) {
            throw new IllegalArgumentException(
                    "Adjustment direction is only allowed for adjustments"
            );
        }

        if (reason == null || reason.isBlank() || reason.length() > 255) {
            throw new IllegalArgumentException(
                    "Reason must contain between 1 and 255 characters"
            );
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException("Invalid idempotency key");
        }

        this.adjustmentDirection = adjustmentDirection;
        this.quantity = quantity;
        this.previousQuantityOnHand = previousQuantityOnHand;
        this.newQuantityOnHand = newQuantityOnHand;
        this.reason = reason;
        this.idempotencyKey = idempotencyKey;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public InventoryMovementType getType() {
        return type;
    }

    public InventoryAdjustmentDirection getAdjustmentDirection() {
        return adjustmentDirection;
    }

    public long getQuantity() {
        return quantity;
    }

    public long getPreviousQuantityOnHand() {
        return previousQuantityOnHand;
    }

    public long getNewQuantityOnHand() {
        return newQuantityOnHand;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
