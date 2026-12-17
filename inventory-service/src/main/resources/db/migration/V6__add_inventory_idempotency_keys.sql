ALTER TABLE inventory_movements
    ADD COLUMN idempotency_key VARCHAR(100);

ALTER TABLE inventory_reservations
    ADD COLUMN idempotency_key VARCHAR(100);

-- Identifica registros criados antes da implementação da idempotência.
UPDATE inventory_movements
SET idempotency_key = 'legacy:' || id::text
WHERE idempotency_key IS NULL;

UPDATE inventory_reservations
SET idempotency_key = 'legacy:' || id::text
WHERE idempotency_key IS NULL;

ALTER TABLE inventory_movements
    ALTER COLUMN idempotency_key SET NOT NULL;

ALTER TABLE inventory_reservations
    ALTER COLUMN idempotency_key SET NOT NULL;

CREATE UNIQUE INDEX uk_inventory_movements_product_idempotency
    ON inventory_movements (product_id, idempotency_key);

CREATE UNIQUE INDEX uk_inventory_reservations_product_idempotency
    ON inventory_reservations (product_id, idempotency_key);