ALTER TABLE carts
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

ALTER TABLE carts
    ADD CONSTRAINT ck_carts_status
        CHECK (status IN ('ACTIVE', 'COMPLETED'));

CREATE UNIQUE INDEX uq_carts_one_active_per_user
    ON carts(user_id)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_carts_user_status_updated_at
    ON carts(user_id, status, updated_at DESC);