-- RECEBIDO must never carry a consumption flag under the preparation-based stock model.
-- Legacy create-time decrements left stock_decremented=true on RECEBIDO rows, which made
-- EM_PREPARO skip the real stock_qty update via alreadyConsumedStock().
UPDATE order_items oi
SET stock_decremented = FALSE,
    stock_qty_decremented = 0
FROM orders o
WHERE oi.order_id = o.id
  AND o.status = 'RECEBIDO'
  AND oi.stock_decremented = TRUE;
