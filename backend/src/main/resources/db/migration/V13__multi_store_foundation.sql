-- Multi-store foundation.
-- Existing commercial data stays attached to one legacy store (the earliest store_settings row).
-- Plans, subscriptions and visual identity are intentionally not created here; future tables
-- should reference stores(id) instead of widening this root.
-- V1-V12 are left untouched.

CREATE TABLE stores (
    id BIGSERIAL PRIMARY KEY,
    trade_name VARCHAR(255) NOT NULL,
    slug VARCHAR(80) NOT NULL,
    status VARCHAR(16) NOT NULL,
    legacy BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_stores_slug UNIQUE (slug),
    CONSTRAINT ck_stores_status CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT ck_stores_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
);

CREATE UNIQUE INDEX uq_stores_one_legacy ON stores (legacy) WHERE legacy;

COMMENT ON TABLE stores IS
    'Establishment root. Future plan, subscription and branding tables should reference stores(id).';

CREATE FUNCTION pedeai_slugify(raw TEXT) RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
SET search_path = public
AS $$
DECLARE
    normalized TEXT;
BEGIN
    normalized := lower(coalesce(raw, ''));
    normalized := translate(
            normalized,
            'áàâãäåéèêëíìîïóòôõöúùûüçñý',
            'aaaaaaeeeeiiiiooooouuuucny');
    normalized := regexp_replace(normalized, '[^a-z0-9]+', '-', 'g');
    normalized := trim(BOTH '-' FROM normalized);
    IF normalized IS NULL OR normalized = '' THEN
        RETURN 'loja';
    END IF;
    IF char_length(normalized) > 80 THEN
        normalized := trim(BOTH '-' FROM left(normalized, 80));
    END IF;
    IF normalized IS NULL OR normalized = '' THEN
        RETURN 'loja';
    END IF;
    RETURN normalized;
END;
$$;

ALTER TABLE store_settings ADD COLUMN store_id BIGINT;

DO $$
DECLARE
    rec RECORD;
    first_settings_id BIGINT;
    base_slug TEXT;
    candidate TEXT;
    suffix INT;
    new_store_id BIGINT;
BEGIN
    SELECT MIN(id) INTO first_settings_id FROM store_settings;

    FOR rec IN SELECT id, name FROM store_settings ORDER BY id LOOP
        base_slug := pedeai_slugify(rec.name);
        candidate := base_slug;
        suffix := 2;
        WHILE EXISTS (SELECT 1 FROM stores WHERE slug = candidate) LOOP
            candidate := left(base_slug, 60) || '-' || suffix::TEXT;
            suffix := suffix + 1;
            IF suffix > 1000 THEN
                RAISE EXCEPTION 'could not allocate a unique slug for store_settings %', rec.id;
            END IF;
        END LOOP;

        INSERT INTO stores (trade_name, slug, status, legacy)
        VALUES (rec.name, candidate, 'ACTIVE', rec.id = first_settings_id)
        RETURNING id INTO new_store_id;

        UPDATE store_settings
        SET store_id = new_store_id
        WHERE id = rec.id;
    END LOOP;
END;
$$;

INSERT INTO stores (trade_name, slug, status, legacy)
SELECT 'Loja', 'loja', 'ACTIVE', TRUE
WHERE NOT EXISTS (SELECT 1 FROM stores)
  AND (
      EXISTS (SELECT 1 FROM categories)
      OR EXISTS (SELECT 1 FROM products)
      OR EXISTS (SELECT 1 FROM extras)
      OR EXISTS (SELECT 1 FROM discounts)
      OR EXISTS (SELECT 1 FROM orders)
      OR EXISTS (SELECT 1 FROM order_daily_sequence)
      OR EXISTS (SELECT 1 FROM order_idempotency_keys)
  );

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM store_settings WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'store_settings row was not linked to a store';
    END IF;
END;
$$;

ALTER TABLE store_settings
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE store_settings
    ADD CONSTRAINT uq_store_settings_store UNIQUE (store_id);

ALTER TABLE store_settings
    ADD CONSTRAINT fk_store_settings_store
        FOREIGN KEY (store_id) REFERENCES stores (id);

CREATE INDEX idx_store_settings_store ON store_settings (store_id);

-- Categories, products and extras: the historical catalog belongs to the legacy store.
ALTER TABLE categories ADD COLUMN store_id BIGINT;

UPDATE categories
SET store_id = (SELECT id FROM stores WHERE legacy = TRUE);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM categories WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'categories could not be assigned to the legacy store';
    END IF;
END;
$$;

ALTER TABLE categories
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE categories
    ADD CONSTRAINT fk_categories_store FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE categories
    ADD CONSTRAINT uq_categories_store_id UNIQUE (store_id, id);

CREATE INDEX idx_categories_store ON categories (store_id);

ALTER TABLE products ADD COLUMN store_id BIGINT;

UPDATE products p
SET store_id = c.store_id
FROM categories c
WHERE p.category_id = c.id;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM products WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'products could not be assigned to a store';
    END IF;
END;
$$;

ALTER TABLE products
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE products
    ADD CONSTRAINT fk_products_store FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE products
    ADD CONSTRAINT uq_products_store_id UNIQUE (store_id, id);

ALTER TABLE products
    ADD CONSTRAINT fk_products_store_category
        FOREIGN KEY (store_id, category_id) REFERENCES categories (store_id, id);

CREATE INDEX idx_products_store ON products (store_id);

ALTER TABLE extras ADD COLUMN store_id BIGINT;

UPDATE extras e
SET store_id = c.store_id
FROM categories c
WHERE e.category_id = c.id;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM extras WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'extras could not be assigned to a store';
    END IF;
END;
$$;

ALTER TABLE extras
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE extras
    ADD CONSTRAINT fk_extras_store FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE extras
    ADD CONSTRAINT uq_extras_store_id UNIQUE (store_id, id);

ALTER TABLE extras
    ADD CONSTRAINT fk_extras_store_category
        FOREIGN KEY (store_id, category_id) REFERENCES categories (store_id, id);

CREATE INDEX idx_extras_store ON extras (store_id);

ALTER TABLE product_extras ADD COLUMN store_id BIGINT;

UPDATE product_extras pe
SET store_id = p.store_id
FROM products p
WHERE pe.product_id = p.id;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM product_extras pe
                 JOIN extras e ON e.id = pe.extra_id
        WHERE pe.store_id IS DISTINCT FROM e.store_id
    ) THEN
        RAISE EXCEPTION 'product_extras links a product and an extra from different stores';
    END IF;
    IF EXISTS (SELECT 1 FROM product_extras WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'product_extras could not be assigned to a store';
    END IF;
END;
$$;

ALTER TABLE product_extras
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE product_extras
    ADD CONSTRAINT fk_product_extras_store_product
        FOREIGN KEY (store_id, product_id) REFERENCES products (store_id, id) ON DELETE CASCADE;

ALTER TABLE product_extras
    ADD CONSTRAINT fk_product_extras_store_extra
        FOREIGN KEY (store_id, extra_id) REFERENCES extras (store_id, id) ON DELETE CASCADE;

CREATE OR REPLACE FUNCTION pedeai_product_extra_same_store()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public
AS $$
DECLARE
    product_store BIGINT;
    extra_store BIGINT;
BEGIN
    SELECT store_id INTO product_store FROM products WHERE id = NEW.product_id;
    SELECT store_id INTO extra_store FROM extras WHERE id = NEW.extra_id;
    IF product_store IS NULL OR extra_store IS NULL OR product_store <> extra_store THEN
        RAISE EXCEPTION 'product and extra must belong to the same store';
    END IF;
    NEW.store_id := product_store;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_product_extra_same_store
    BEFORE INSERT OR UPDATE ON product_extras
    FOR EACH ROW
    EXECUTE FUNCTION pedeai_product_extra_same_store();

ALTER TABLE discounts ADD COLUMN store_id BIGINT;

UPDATE discounts
SET store_id = (SELECT id FROM stores WHERE legacy = TRUE);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM discounts WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'discounts could not be assigned to the legacy store';
    END IF;
END;
$$;

ALTER TABLE discounts
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE discounts
    ADD CONSTRAINT fk_discounts_store FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE discounts
    ADD CONSTRAINT uq_discounts_store_id UNIQUE (store_id, id);

CREATE INDEX idx_discounts_store ON discounts (store_id);

ALTER TABLE discount_categories ADD COLUMN store_id BIGINT;

UPDATE discount_categories dc
SET store_id = d.store_id
FROM discounts d
WHERE dc.discount_id = d.id;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM discount_categories dc
                 JOIN categories c ON c.id = dc.category_id
        WHERE dc.store_id IS DISTINCT FROM c.store_id
    ) THEN
        RAISE EXCEPTION 'discount_categories links a discount and a category from different stores';
    END IF;
    IF EXISTS (SELECT 1 FROM discount_categories WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'discount_categories could not be assigned to a store';
    END IF;
END;
$$;

ALTER TABLE discount_categories
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE discount_categories
    ADD CONSTRAINT fk_discount_categories_store_discount
        FOREIGN KEY (store_id, discount_id) REFERENCES discounts (store_id, id) ON DELETE CASCADE;

ALTER TABLE discount_categories
    ADD CONSTRAINT fk_discount_categories_store_category
        FOREIGN KEY (store_id, category_id) REFERENCES categories (store_id, id) ON DELETE CASCADE;

CREATE OR REPLACE FUNCTION pedeai_discount_category_same_store()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public
AS $$
DECLARE
    discount_store BIGINT;
    category_store BIGINT;
BEGIN
    SELECT store_id INTO discount_store FROM discounts WHERE id = NEW.discount_id;
    SELECT store_id INTO category_store FROM categories WHERE id = NEW.category_id;
    IF discount_store IS NULL OR category_store IS NULL OR discount_store <> category_store THEN
        RAISE EXCEPTION 'discount and category must belong to the same store';
    END IF;
    NEW.store_id := discount_store;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_discount_category_same_store
    BEFORE INSERT OR UPDATE ON discount_categories
    FOR EACH ROW
    EXECUTE FUNCTION pedeai_discount_category_same_store();

ALTER TABLE orders ADD COLUMN store_id BIGINT;

UPDATE orders
SET store_id = (SELECT id FROM stores WHERE legacy = TRUE);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM orders WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'orders could not be assigned to the legacy store';
    END IF;
END;
$$;

ALTER TABLE orders
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE orders
    ADD CONSTRAINT fk_orders_store FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE orders
    ADD CONSTRAINT uq_orders_store_id UNIQUE (store_id, id);

CREATE INDEX idx_orders_store ON orders (store_id);

DROP INDEX IF EXISTS uq_orders_public_code_per_day;

CREATE UNIQUE INDEX uq_orders_public_code_per_store_day
    ON orders (store_id, order_date, public_code);

ALTER TABLE order_items ADD COLUMN store_id BIGINT;

UPDATE order_items oi
SET store_id = o.store_id
FROM orders o
WHERE oi.order_id = o.id;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM order_items WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'order_items could not be assigned to a store';
    END IF;
    IF EXISTS (
        SELECT 1
        FROM order_items oi
                 JOIN products p ON p.id = oi.product_id
        WHERE oi.product_id IS NOT NULL
          AND oi.store_id IS DISTINCT FROM p.store_id
    ) THEN
        RAISE EXCEPTION 'order_items references a product from another store';
    END IF;
END;
$$;

ALTER TABLE order_items
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE order_items
    ADD CONSTRAINT fk_order_items_store_order
        FOREIGN KEY (store_id, order_id) REFERENCES orders (store_id, id) ON DELETE CASCADE;

CREATE INDEX idx_order_items_store ON order_items (store_id);

CREATE OR REPLACE FUNCTION pedeai_order_item_same_store()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = public
AS $$
DECLARE
    order_store BIGINT;
    product_store BIGINT;
BEGIN
    SELECT store_id INTO order_store FROM orders WHERE id = NEW.order_id;
    IF order_store IS NULL OR order_store IS DISTINCT FROM NEW.store_id THEN
        RAISE EXCEPTION 'order item store_id does not match the order';
    END IF;
    IF NEW.product_id IS NOT NULL THEN
        SELECT store_id INTO product_store FROM products WHERE id = NEW.product_id;
        IF product_store IS DISTINCT FROM NEW.store_id THEN
            RAISE EXCEPTION 'order item product belongs to another store';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_order_item_same_store
    BEFORE INSERT OR UPDATE ON order_items
    FOR EACH ROW
    EXECUTE FUNCTION pedeai_order_item_same_store();

-- order_item_extras keeps a name/price snapshot and has no extra_id.
-- Store ownership is inherited from order_items. Cross-store extras are rejected when the order is written.

ALTER TABLE order_daily_sequence ADD COLUMN store_id BIGINT;

UPDATE order_daily_sequence
SET store_id = (SELECT id FROM stores WHERE legacy = TRUE);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM order_daily_sequence WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'order_daily_sequence could not be assigned to the legacy store';
    END IF;
END;
$$;

ALTER TABLE order_daily_sequence
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE order_daily_sequence
    DROP CONSTRAINT order_daily_sequence_pkey;

ALTER TABLE order_daily_sequence
    ADD CONSTRAINT order_daily_sequence_pkey PRIMARY KEY (store_id, order_date);

ALTER TABLE order_daily_sequence
    ADD CONSTRAINT fk_order_daily_sequence_store
        FOREIGN KEY (store_id) REFERENCES stores (id);

ALTER TABLE order_idempotency_keys ADD COLUMN store_id BIGINT;

UPDATE order_idempotency_keys k
SET store_id = o.store_id
FROM orders o
WHERE k.order_id = o.id
  AND k.store_id IS NULL;

UPDATE order_idempotency_keys
SET store_id = (SELECT id FROM stores WHERE legacy = TRUE)
WHERE store_id IS NULL;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM order_idempotency_keys WHERE store_id IS NULL) THEN
        RAISE EXCEPTION 'order_idempotency_keys could not be assigned to a store';
    END IF;
END;
$$;

ALTER TABLE order_idempotency_keys
    ALTER COLUMN store_id SET NOT NULL;

ALTER TABLE order_idempotency_keys
    DROP CONSTRAINT order_idempotency_keys_pkey;

ALTER TABLE order_idempotency_keys
    ADD CONSTRAINT order_idempotency_keys_pkey PRIMARY KEY (store_id, idempotency_key);

ALTER TABLE order_idempotency_keys
    ADD CONSTRAINT fk_order_idempotency_keys_store
        FOREIGN KEY (store_id) REFERENCES stores (id);

CREATE TABLE store_memberships (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    store_id BIGINT NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, store_id)
);

CREATE INDEX idx_store_memberships_store ON store_memberships (store_id);

DROP FUNCTION pedeai_slugify(TEXT);
