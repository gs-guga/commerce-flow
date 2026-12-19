ALTER TABLE cart_items
    ADD COLUMN last_known_quantity_available BIGINT,
    ADD COLUMN inventory_checked_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE cart_items
    ADD CONSTRAINT ck_cart_items_last_known_available_non_negative
        CHECK (
            last_known_quantity_available IS NULL
                OR last_known_quantity_available >= 0
            );