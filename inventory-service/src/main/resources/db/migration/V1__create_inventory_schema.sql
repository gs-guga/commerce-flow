CREATE TABLE inventory_items (
                                 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

                                 product_id UUID NOT NULL UNIQUE,

                                 quantity_on_hand BIGINT NOT NULL DEFAULT 0,
                                 quantity_reserved BIGINT NOT NULL DEFAULT 0,

                                 version BIGINT NOT NULL DEFAULT 0,

                                 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                 CONSTRAINT ck_inventory_items_quantity_on_hand
                                     CHECK (quantity_on_hand >= 0),

                                 CONSTRAINT ck_inventory_items_quantity_reserved
                                     CHECK (quantity_reserved >= 0),

                                 CONSTRAINT ck_inventory_items_reserved_limit
                                     CHECK (quantity_reserved <= quantity_on_hand)
);