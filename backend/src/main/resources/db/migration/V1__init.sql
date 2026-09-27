CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL
);

CREATE TABLE store_settings (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    whatsapp_e164 VARCHAR(32) NOT NULL,
    address TEXT NOT NULL,
    delivery_enabled BOOLEAN NOT NULL,
    pickup_enabled BOOLEAN NOT NULL,
    delivery_fee NUMERIC(12, 2) NOT NULL,
    min_order_amount NUMERIC(12, 2),
    hours_text TEXT
);

CREATE TABLE categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    category_id BIGINT NOT NULL REFERENCES categories (id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    price NUMERIC(12, 2) NOT NULL,
    image_path VARCHAR(512),
    track_stock BOOLEAN NOT NULL DEFAULT FALSE,
    stock_qty INT NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
    available BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE extras (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    available BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE product_extras (
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    extra_id BIGINT NOT NULL REFERENCES extras (id) ON DELETE CASCADE,
    PRIMARY KEY (product_id, extra_id)
);

CREATE TABLE order_daily_sequence (
    order_date DATE PRIMARY KEY,
    last_number INT NOT NULL
);

CREATE TABLE orders (
    id BIGSERIAL PRIMARY KEY,
    public_code VARCHAR(32) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL,
    fulfillment_type VARCHAR(16) NOT NULL,
    customer_name VARCHAR(255) NOT NULL,
    customer_phone VARCHAR(32) NOT NULL,
    address_street VARCHAR(255),
    address_number VARCHAR(64),
    address_complement VARCHAR(255),
    address_neighborhood VARCHAR(255),
    address_city VARCHAR(255),
    payment_method VARCHAR(16) NOT NULL,
    subtotal NUMERIC(12, 2) NOT NULL,
    delivery_fee NUMERIC(12, 2) NOT NULL,
    total NUMERIC(12, 2) NOT NULL,
    whatsapp_message TEXT NOT NULL,
    whatsapp_url TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id BIGINT REFERENCES products (id) ON DELETE SET NULL,
    product_name VARCHAR(255) NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    quantity INT NOT NULL CHECK (quantity >= 1),
    notes TEXT,
    stock_decremented BOOLEAN NOT NULL DEFAULT FALSE,
    stock_qty_decremented INT NOT NULL DEFAULT 0
);

CREATE TABLE order_item_extras (
    id BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT NOT NULL REFERENCES order_items (id) ON DELETE CASCADE,
    extra_name VARCHAR(255) NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    quantity INT NOT NULL CHECK (quantity >= 1)
);

CREATE TABLE order_idempotency_keys (
    idempotency_key VARCHAR(64) PRIMARY KEY,
    order_id BIGINT REFERENCES orders (id)
);

INSERT INTO store_settings (
    name, whatsapp_e164, address, delivery_enabled, pickup_enabled,
    delivery_fee, min_order_amount, hours_text
) VALUES (
    'Hamburgueria',
    '5511999999999',
    'Rua da Loja, 100 - Centro',
    TRUE,
    TRUE,
    8.00,
    0.00,
    'Ter–Dom 18h–23h'
);

INSERT INTO categories (name, sort_order, active) VALUES ('Burgers', 1, TRUE);

INSERT INTO products (
    category_id, name, description, price, track_stock, stock_qty, available, sort_order
) VALUES (
    1, 'Classic Burger', 'Pão, carne, queijo e salada', 29.90, FALSE, 0, TRUE, 1
);

INSERT INTO extras (name, price, available, active) VALUES ('Bacon', 5.00, TRUE, TRUE);
