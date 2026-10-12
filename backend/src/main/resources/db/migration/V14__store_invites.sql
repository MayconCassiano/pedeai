CREATE TABLE store_invites (
    id BIGSERIAL PRIMARY KEY,
    store_id BIGINT NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_by_user_id BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT uq_store_invites_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_store_invites_token_hash CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_store_invites_used_xor_revoked CHECK (used_at IS NULL OR revoked_at IS NULL)
);

CREATE INDEX idx_store_invites_store_created ON store_invites (store_id, created_at DESC);

CREATE UNIQUE INDEX uq_store_invites_active_email
    ON store_invites (store_id, email)
    WHERE used_at IS NULL AND revoked_at IS NULL;

COMMENT ON TABLE store_invites IS
    'One-time store-admin invitations. Only the SHA-256 hash of the invite token is stored.';
