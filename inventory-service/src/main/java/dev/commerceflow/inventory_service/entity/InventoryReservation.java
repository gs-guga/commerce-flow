package dev.commerceflow.inventory_service.entity;

import dev.commerceflow.inventory_service.enums.InventoryReservationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "inventory_reservations")
public class InventoryReservation {

    private static final Duration DEFAULT_TTL =
            Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(nullable = false, updatable = false)
    private long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_status", nullable = false, length = 20)
    private InventoryReservationStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(
            name = "idempotency_key",
            nullable = false,
            updatable = false,
            length = 100
    )
    private String idempotencyKey;

    protected InventoryReservation() {
    }

    public InventoryReservation(UUID productId, long quantity) {
        this(
                productId,
                quantity,
                UUID.randomUUID().toString()
        );
    }

    public InventoryReservation(
            UUID productId,
            long quantity,
            String idempotencyKey
    ) {
        this(
                productId,
                quantity,
                idempotencyKey,
                Instant.now().plus(DEFAULT_TTL)
        );
    }

    public InventoryReservation(
            UUID productId,
            long quantity,
            String idempotencyKey,
            Instant expiresAt
    ) {
        this.productId = Objects.requireNonNull(
                productId,
                "Product ID must not be null"
        );

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Reservation quantity must be positive"
            );
        }

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new IllegalArgumentException(
                    "Invalid idempotency key"
            );
        }

        this.expiresAt = Objects.requireNonNull(
                expiresAt,
                "Expiration date must not be null"
        );

        this.quantity = quantity;
        this.status = InventoryReservationStatus.ACTIVE;
        this.idempotencyKey = idempotencyKey;
    }

    public boolean isActive() {
        return status == InventoryReservationStatus.ACTIVE;
    }

    public boolean release() {
        if (!isActive()) {
            return false;
        }

        status = InventoryReservationStatus.RELEASED;

        return true;
    }

    public boolean expire(Instant now) {
        Objects.requireNonNull(now, "Current time must not be null");

        if (!isActive() || expiresAt.isAfter(now)) {
            return false;
        }

        status = InventoryReservationStatus.EXPIRED;

        return true;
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

    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public long getQuantity() {
        return quantity;
    }

    public InventoryReservationStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}