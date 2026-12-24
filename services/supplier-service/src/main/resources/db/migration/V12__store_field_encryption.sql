-- Envelope encryption for store PAN, bank account, and buyer refund account.
-- Columns are widened so AES-GCM ciphertext fits. Plaintext rows stay readable until backfill.

ALTER TABLE wholesale_stores
    ALTER COLUMN pan TYPE VARCHAR(512),
    ALTER COLUMN bank_account_number TYPE VARCHAR(512);

ALTER TABLE wholesale_orders
    ALTER COLUMN buyer_refund_bank_account_number TYPE VARCHAR(512);

CREATE TABLE IF NOT EXISTS store_data_keys (
    store_id        BIGINT PRIMARY KEY REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    wrapped_dek     TEXT NOT NULL,
    key_version     INT NOT NULL DEFAULT 1,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    rotated_at      TIMESTAMPTZ
);
