package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryItemTests {

    @Test
    void shouldCalculateAvailableQuantity() {
        InventoryItem item = new InventoryItem(UUID.randomUUID(), 15, 4);

        assertEquals(11, item.getQuantityAvailable());
    }

    @Test
    void shouldRejectNegativeQuantityOnHand() {
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryItem(UUID.randomUUID(), -1, 0));
    }

    @Test
    void shouldRejectNegativeReservedQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryItem(UUID.randomUUID(), 5, -1));
    }

    @Test
    void shouldRejectReservedQuantityGreaterThanQuantityOnHand() {
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryItem(UUID.randomUUID(), 5, 6));
    }

    @Test
    void shouldKeepPreviousQuantitiesWhenAnInvalidUpdateIsAttempted() {
        InventoryItem item = new InventoryItem(UUID.randomUUID(), 10, 2);

        assertThrows(IllegalArgumentException.class,
                () -> item.updateQuantities(4, 5));

        assertEquals(10, item.getQuantityOnHand());
        assertEquals(2, item.getQuantityReserved());
        assertEquals(8, item.getQuantityAvailable());
    }
}
