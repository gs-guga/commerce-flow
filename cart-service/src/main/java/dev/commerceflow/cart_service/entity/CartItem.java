package dev.commerceflow.cart_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "cart_items")
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_sku", length = 50)
    private String productSku;

    @Column(name = "product_name", length = 150)
    private String productName;

    @Column(name = "unit_price", precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "last_known_quantity_available")
    private Long lastKnownQuantityAvailable;

    @Column(name = "inventory_checked_at")
    private Instant inventoryCheckedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CartItem() {
    }

    public CartItem(Cart cart, UUID productId, int quantity) {
        this(cart, productId, null, null, null, quantity);
    }

    public CartItem(
            Cart cart,
            UUID productId,
            String productSku,
            String productName,
            BigDecimal unitPrice,
            int quantity
    ) {
        this.cart = Objects.requireNonNull(
                cart,
                "cart must not be null"
        );

        this.productId = Objects.requireNonNull(
                productId,
                "productId must not be null"
        );

        this.productSku = productSku;
        this.productName = productName;
        this.unitPrice = unitPrice;

        updateQuantity(quantity);
    }

    public void updateProductSnapshot(
            String productSku,
            String productName,
            BigDecimal unitPrice
    ) {
        this.productSku = Objects.requireNonNull(
                productSku,
                "productSku must not be null"
        );

        this.productName = Objects.requireNonNull(
                productName,
                "productName must not be null"
        );

        this.unitPrice = Objects.requireNonNull(
                unitPrice,
                "unitPrice must not be null"
        );

        if (unitPrice.signum() < 0) {
            throw new IllegalArgumentException(
                    "Unit price cannot be negative"
            );
        }
    }

    public void updateInventoryAvailability(
            long quantityAvailable,
            Instant checkedAt
    ) {
        if (quantityAvailable < 0) {
            throw new IllegalArgumentException(
                    "Available quantity cannot be negative"
            );
        }

        this.lastKnownQuantityAvailable = quantityAvailable;
        this.inventoryCheckedAt = Objects.requireNonNull(
                checkedAt,
                "checkedAt must not be null"
        );
    }

    public void updateQuantity(int quantity) {
        validatePositiveQuantity(quantity);
        this.quantity = quantity;
    }

    public void increaseQuantity(int additionalQuantity) {
        validatePositiveQuantity(additionalQuantity);

        if (additionalQuantity > Integer.MAX_VALUE - quantity) {
            throw new IllegalArgumentException(
                    "Cart item quantity exceeds the supported limit"
            );
        }

        this.quantity += additionalQuantity;
    }

    private void validatePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero"
            );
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

    public UUID getId() {
        return id;
    }

    public Cart getCart() {
        return cart;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductSku() {
        return productSku;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public Long getLastKnownQuantityAvailable() {
        return lastKnownQuantityAvailable;
    }

    public Instant getInventoryCheckedAt() {
        return inventoryCheckedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}