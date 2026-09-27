-- Quantity stock is no longer used. Order rows, item snapshots (name, price, quantity)
-- and extras stay intact. Only operational stock columns are removed.
ALTER TABLE products DROP COLUMN IF EXISTS track_stock;
ALTER TABLE products DROP COLUMN IF EXISTS stock_qty;

ALTER TABLE order_items DROP COLUMN IF EXISTS stock_decremented;
ALTER TABLE order_items DROP COLUMN IF EXISTS stock_qty_decremented;
