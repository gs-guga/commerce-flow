package dev.commerceflow.inventory_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "inventory_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "product_id", nullable = false, unique = true)
    private UUID productId;

    @Column(name = "quantity_on_hand", nullable = false)
    private long quantityOnHand;

    @Column(name = "quantity_reserved", nullable = false)
    private long quantityReserved;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InventoryItem(UUID productId, long quantityOnHand, long quantityReserved) {
        this.productId = Objects.requireNonNull(productId, "productId must not be null");
        updateQuantities(quantityOnHand, quantityReserved);
    }

    public long getQuantityAvailable() {
        return quantityOnHand - quantityReserved;
    }

    public void updateQuantities(long quantityOnHand, long quantityReserved) {
        validateQuantities(quantityOnHand, quantityReserved);
        this.quantityOnHand = quantityOnHand;
        this.quantityReserved = quantityReserved;
    }

    private void validateQuantities(long quantityOnHand, long quantityReserved) {
        if (quantityOnHand < 0) {
            throw new IllegalArgumentException("Quantity on hand cannot be negative");
        }
        if (quantityReserved < 0) {
            throw new IllegalArgumentException("Quantity reserved cannot be negative");
        }
        if (quantityReserved > quantityOnHand) {
            throw new IllegalArgumentException("Quantity reserved cannot exceed quantity on hand");
        }
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
