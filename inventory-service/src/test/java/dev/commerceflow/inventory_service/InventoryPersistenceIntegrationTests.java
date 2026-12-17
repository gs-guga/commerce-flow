package dev.commerceflow.inventory_service;

import dev.commerceflow.inventory_service.entity.InventoryItem;
import dev.commerceflow.inventory_service.repository.InventoryItemRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@InventoryIntegrationTest
@Transactional
class InventoryPersistenceIntegrationTests {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Test
    void shouldApplyAndValidateAllInventoryMigrations() {
        assertTrue(flyway.info().current() != null);

        assertEquals(
                flyway.info().all().length,
                flyway.info().applied().length
        );

        assertDoesNotThrow(flyway::validate);
    }

    @Test
    void shouldPersistInventoryItemAndFindItByProductId() {
        UUID productId = UUID.randomUUID();

        InventoryItem saved = inventoryItemRepository.saveAndFlush(
                new InventoryItem(productId, 12, 3)
        );

        InventoryItem found = inventoryItemRepository.findByProductId(productId)
                .orElseThrow();

        assertEquals(saved.getId(), found.getId());
        assertEquals(12L, found.getQuantityOnHand());
        assertEquals(3L, found.getQuantityReserved());
        assertEquals(9L, found.getQuantityAvailable());
        assertTrue(inventoryItemRepository.existsByProductId(productId));
    }

    @Test
    void shouldEnforceNonNegativeInventoryQuantityAtDatabaseLevel() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertInventoryItem(UUID.randomUUID(), -1, 0)
        );
    }

    @Test
    void shouldPreventReservedQuantityFromExceedingOnHandAtDatabaseLevel() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertInventoryItem(UUID.randomUUID(), 5, 6)
        );
    }

    @Test
    void shouldEnforceAdjustmentDirectionConstraintAtDatabaseLevel() {
        UUID productId = UUID.randomUUID();
        insertInventoryItem(productId, 10, 0);

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO inventory_movements (
                            product_id,
                            movement_type,
                            adjustment_direction,
                            quantity,
                            previous_quantity_on_hand,
                            new_quantity_on_hand,
                            reason,
                            idempotency_key
                        ) VALUES (?, 'ADJUSTMENT', NULL, 1, 10, 11,
                                  'Invalid adjustment', ?)
                        """,
                        productId,
                        UUID.randomUUID().toString()
                )
        );
    }

    @Test
    void shouldEnforceMovementIdempotencyUniqueConstraintAtDatabaseLevel() {
        UUID productId = UUID.randomUUID();
        String idempotencyKey = UUID.randomUUID().toString();

        insertInventoryItem(productId, 10, 0);
        insertMovement(productId, idempotencyKey);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertMovement(productId, idempotencyKey)
        );
    }

    @Test
    void shouldEnforceReservationIdempotencyUniqueConstraintAtDatabaseLevel() {
        UUID productId = UUID.randomUUID();
        String idempotencyKey = UUID.randomUUID().toString();

        insertInventoryItem(productId, 10, 0);
        insertReservation(productId, idempotencyKey);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertReservation(productId, idempotencyKey)
        );
    }

    @Test
    void shouldRejectMovementForProductWithoutInventoryItemAtDatabaseLevel() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertMovement(
                        UUID.randomUUID(),
                        UUID.randomUUID().toString()
                )
        );
    }

    @Test
    void shouldRejectReservationForProductWithoutInventoryItemAtDatabaseLevel() {
        assertThrows(
                DataIntegrityViolationException.class,
                () -> insertReservation(
                        UUID.randomUUID(),
                        UUID.randomUUID().toString()
                )
        );
    }

    @Test
    void shouldEnforcePositiveReservationQuantityAtDatabaseLevel() {
        UUID productId = UUID.randomUUID();
        insertInventoryItem(productId, 10, 0);

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO inventory_reservations (
                            product_id,
                            quantity,
                            reservation_status,
                            version,
                            idempotency_key
                        ) VALUES (?, 0, 'ACTIVE', 0, ?)
                        """,
                        productId,
                        UUID.randomUUID().toString()
                )
        );
    }

    private void insertInventoryItem(
            UUID productId,
            long quantityOnHand,
            long quantityReserved
    ) {
        jdbcTemplate.update("""
                INSERT INTO inventory_items (
                    product_id,
                    quantity_on_hand,
                    quantity_reserved,
                    version
                ) VALUES (?, ?, ?, 0)
                """,
                productId,
                quantityOnHand,
                quantityReserved
        );
    }

    private void insertMovement(UUID productId, String idempotencyKey) {
        jdbcTemplate.update("""
                INSERT INTO inventory_movements (
                    product_id,
                    movement_type,
                    adjustment_direction,
                    quantity,
                    previous_quantity_on_hand,
                    new_quantity_on_hand,
                    reason,
                    idempotency_key
                ) VALUES (?, 'ENTRY', NULL, 1, 0, 1,
                          'Repository integration test', ?)
                """,
                productId,
                idempotencyKey
        );
    }

    private void insertReservation(UUID productId, String idempotencyKey) {
        jdbcTemplate.update("""
                INSERT INTO inventory_reservations (
                    product_id,
                    quantity,
                    reservation_status,
                    version,
                    idempotency_key
                ) VALUES (?, 1, 'ACTIVE', 0, ?)
                """,
                productId,
                idempotencyKey
        );
    }
}
