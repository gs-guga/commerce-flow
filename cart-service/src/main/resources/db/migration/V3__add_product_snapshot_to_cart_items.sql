ALTER TABLE cart_items
    ADD COLUMN product_sku VARCHAR(50),
    ADD COLUMN product_name VARCHAR(150),
    ADD COLUMN unit_price NUMERIC(19, 2);

ALTER TABLE cart_items
    ADD CONSTRAINT ck_cart_items_unit_price_non_negative
        CHECK (unit_price IS NULL OR unit_price >= 0);