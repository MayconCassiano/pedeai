CREATE TABLE discounts (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    value NUMERIC(12, 2) NOT NULL CHECK (value > 0),
    value_type VARCHAR(16) NOT NULL,
    scope VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    starts_on DATE NOT NULL,
    ends_on DATE,
    min_order_amount NUMERIC(12, 2),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE discount_categories (
    discount_id BIGINT NOT NULL REFERENCES discounts (id) ON DELETE CASCADE,
    category_id BIGINT NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    PRIMARY KEY (discount_id, category_id)
);

ALTER TABLE orders
    ADD COLUMN discount_name VARCHAR(80),
    ADD COLUMN discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0;

CREATE INDEX idx_discounts_active_dates ON discounts (active, starts_on, ends_on);
