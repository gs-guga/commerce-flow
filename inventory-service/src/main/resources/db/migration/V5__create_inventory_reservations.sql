CREATE TABLE inventory_reservations (
                                        id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

                                        product_id UUID NOT NULL,

                                        quantity BIGINT NOT NULL,

                                        reservation_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

                                        version BIGINT NOT NULL DEFAULT 0,

                                        created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                        updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                        CONSTRAINT fk_inventory_reservations_product
                                            FOREIGN KEY (product_id)
                                                REFERENCES inventory_items (product_id)
                                                ON DELETE RESTRICT,

                                        CONSTRAINT ck_inventory_reservations_quantity
                                            CHECK (quantity > 0),

                                        CONSTRAINT ck_inventory_reservations_status
                                            CHECK (reservation_status IN ('ACTIVE', 'RELEASED'))
);

CREATE INDEX idx_inventory_reservations_product_created
    ON inventory_reservations (product_id, created_at DESC);