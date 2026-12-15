ALTER TABLE inventory_movements
    ADD COLUMN adjustment_direction VARCHAR(20);

ALTER TABLE inventory_movements
    ADD CONSTRAINT ck_inventory_movements_adjustment_direction
        CHECK (
            (
                movement_type = 'ADJUSTMENT'
                    AND adjustment_direction IN ('INCREASE', 'DECREASE')
                )
                OR
            (
                movement_type IN ('ENTRY', 'EXIT')
                    AND adjustment_direction IS NULL
                )
            );