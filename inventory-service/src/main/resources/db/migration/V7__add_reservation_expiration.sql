ALTER TABLE inventory_reservations
    ADD COLUMN expires_at TIMESTAMP WITH TIME ZONE;

-- Reservas existentes recebem um prazo calculado a partir
-- da data original de criação.
UPDATE inventory_reservations
SET expires_at = created_at + INTERVAL '15 minutes'
WHERE expires_at IS NULL;

ALTER TABLE inventory_reservations
    ALTER COLUMN expires_at
        SET DEFAULT (CURRENT_TIMESTAMP + INTERVAL '15 minutes');

ALTER TABLE inventory_reservations
    ALTER COLUMN expires_at SET NOT NULL;

-- Permite registrar o novo estado EXPIRED.
ALTER TABLE inventory_reservations
DROP CONSTRAINT ck_inventory_reservations_status;

ALTER TABLE inventory_reservations
    ADD CONSTRAINT ck_inventory_reservations_status
        CHECK (
            reservation_status IN ('ACTIVE', 'RELEASED', 'EXPIRED')
            );

-- Índice para localizar reservas vencidas.
CREATE INDEX idx_inventory_reservations_expiration
    ON inventory_reservations (
                               reservation_status,
                               expires_at,
                               id
        );