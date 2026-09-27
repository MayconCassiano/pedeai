ALTER TABLE extras
    ADD COLUMN category_id BIGINT REFERENCES categories (id);

UPDATE extras e
SET category_id = COALESCE(
        (
            SELECT p.category_id
            FROM product_extras pe
                     JOIN products p ON p.id = pe.product_id
            WHERE pe.extra_id = e.id
            GROUP BY p.category_id
            ORDER BY COUNT(*) DESC, p.category_id ASC
            LIMIT 1
        ),
        (
            SELECT id
            FROM categories
            WHERE active = TRUE
              AND (
                LOWER(name) LIKE '%hamb%'
                    OR LOWER(name) LIKE '%burg%'
                )
            ORDER BY sort_order ASC, id ASC
            LIMIT 1
        ),
        (
            SELECT id
            FROM categories
            ORDER BY sort_order ASC, id ASC
            LIMIT 1
        )
    )
WHERE category_id IS NULL;

ALTER TABLE extras
    ALTER COLUMN category_id SET NOT NULL;
