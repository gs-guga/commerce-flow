CREATE TABLE inventory_movements (
                                     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

                                     product_id UUID NOT NULL,
                                     movement_type VARCHAR(20) NOT NULL,

                                     quantity BIGINT NOT NULL,
                                     previous_quantity_on_hand BIGINT NOT NULL,
                                     new_quantity_on_hand BIGINT NOT NULL,

                                     reason VARCHAR(255) NOT NULL,
                                     created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                     CONSTRAINT fk_inventory_movements_product
                                         FOREIGN KEY (product_id)
                                             REFERENCES inventory_items (product_id)
                                             ON DELETE RESTRICT,

                                     CONSTRAINT ck_inventory_movements_type
                                         CHECK (movement_type IN ('ENTRY', 'EXIT', 'ADJUSTMENT')),

                                     CONSTRAINT ck_inventory_movements_quantity
                                         CHECK (
                                             (movement_type = 'ADJUSTMENT' AND quantity >= 0)
                                                 OR
                                             (movement_type IN ('ENTRY', 'EXIT') AND quantity > 0)
                                             ),

                                     CONSTRAINT ck_inventory_movements_previous_quantity
                                         CHECK (previous_quantity_on_hand >= 0),

                                     CONSTRAINT ck_inventory_movements_new_quantity
                                         CHECK (new_quantity_on_hand >= 0)
);

CREATE INDEX idx_inventory_movements_product_created
    ON inventory_movements (product_id, created_at DESC);