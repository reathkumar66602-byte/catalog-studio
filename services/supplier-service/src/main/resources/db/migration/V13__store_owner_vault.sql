-- Owner-held bill vault. Catalog Studio servers cannot unwrap the bill DEK
-- without the store owner's key. Existing bills stay plaintext until the owner
-- confirms the vault, so live orders, PDFs, and GSTR-1 keep working.

CREATE TABLE IF NOT EXISTS store_vault_keys (
    store_id         BIGINT PRIMARY KEY REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    kdf_salt         TEXT NOT NULL,
    kdf_iterations   INT NOT NULL DEFAULT 210000,
    wrapped_dek      TEXT NOT NULL,
    key_version      INT NOT NULL DEFAULT 1,
    sealing_enabled  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    confirmed_at     TIMESTAMPTZ,
    rotated_at       TIMESTAMPTZ
);

ALTER TABLE wholesale_orders
    ADD COLUMN IF NOT EXISTS bill_amounts_enc TEXT;

ALTER TABLE wholesale_order_items
    ADD COLUMN IF NOT EXISTS item_amounts_enc TEXT,
    ADD COLUMN IF NOT EXISTS store_id BIGINT;

UPDATE wholesale_order_items i
SET store_id = o.store_id
FROM wholesale_orders o
WHERE o.id = i.order_id
  AND i.store_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_wholesale_orders_store_bill_enc
    ON wholesale_orders (store_id)
    WHERE bill_amounts_enc IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_wholesale_order_items_store
    ON wholesale_order_items (store_id);
