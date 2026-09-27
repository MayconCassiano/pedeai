-- public_code is a daily 4-digit ticket (0001..9999).
-- Uniqueness is per order_date (same calendar day used by order_daily_sequence).
ALTER TABLE orders DROP CONSTRAINT IF EXISTS orders_public_code_key;

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS order_date DATE;

UPDATE orders
SET order_date = (created_at AT TIME ZONE 'America/Sao_Paulo')::date
WHERE order_date IS NULL;

ALTER TABLE orders
    ALTER COLUMN order_date SET NOT NULL;

CREATE UNIQUE INDEX uq_orders_public_code_per_day
    ON orders (public_code, order_date);
