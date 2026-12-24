-- Per-seller data keys for marketplace secrets. Wrapped by the platform data KEK.
-- Existing enc:v1 marketplace ciphertext remains readable.

CREATE TABLE IF NOT EXISTS seller_data_keys (
    user_id         BIGINT PRIMARY KEY,
    wrapped_dek     TEXT NOT NULL,
    key_version     INT NOT NULL DEFAULT 1,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    rotated_at      TIMESTAMPTZ
);
