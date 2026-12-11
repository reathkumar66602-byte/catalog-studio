-- Enterprise all-in-one billing & inventory ledger:
-- 1) IGST / Inter-state supply support on wholesale_orders
-- 2) HSN/SAC code on wholesale_products and wholesale_order_items
-- 3) Immutable stock movements audit ledger (wholesale_stock_movements)
-- 4) Party / Customer Credit Khata (wholesale_parties + wholesale_party_entries)

ALTER TABLE wholesale_orders
    ADD COLUMN IF NOT EXISTS igst_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS supply_type VARCHAR(16)    NOT NULL DEFAULT 'INTRA_STATE';

ALTER TABLE wholesale_products
    ADD COLUMN IF NOT EXISTS hsn_code VARCHAR(16);

CREATE TABLE IF NOT EXISTS wholesale_stock_movements (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    product_id      BIGINT NOT NULL REFERENCES wholesale_products (id) ON DELETE CASCADE,
    variant_id      BIGINT NOT NULL REFERENCES wholesale_variants (id) ON DELETE CASCADE,
    movement_type   VARCHAR(32) NOT NULL,
    qty_delta       INT NOT NULL,
    on_hand_after   INT NOT NULL,
    reserved_after  INT NOT NULL,
    reference_type  VARCHAR(32),
    reference_id    VARCHAR(80),
    note            VARCHAR(500),
    actor_user_id   BIGINT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_stock_mov_type CHECK (movement_type IN (
        'OPENING', 'MANUAL_ADJUST', 'ONLINE_RESERVE', 'ONLINE_RELEASE',
        'ONLINE_SALE', 'OFFLINE_BILL', 'RESTOCK_CANCEL', 'INWARD_GRN'
    ))
);

CREATE INDEX IF NOT EXISTS idx_stock_mov_store_created
    ON wholesale_stock_movements (store_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stock_mov_variant_created
    ON wholesale_stock_movements (variant_id, created_at DESC);

CREATE TABLE IF NOT EXISTS wholesale_parties (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    name            VARCHAR(160) NOT NULL,
    phone           VARCHAR(20),
    email           VARCHAR(255),
    gstin           VARCHAR(20),
    address         VARCHAR(500),
    opening_balance NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    current_balance NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_wholesale_parties_store_name
    ON wholesale_parties (store_id, name);
CREATE INDEX IF NOT EXISTS idx_wholesale_parties_store_phone
    ON wholesale_parties (store_id, phone);

CREATE TABLE IF NOT EXISTS wholesale_party_entries (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    party_id        BIGINT NOT NULL REFERENCES wholesale_parties (id) ON DELETE CASCADE,
    entry_type      VARCHAR(24) NOT NULL,
    amount          NUMERIC(14, 2) NOT NULL,
    balance_after   NUMERIC(14, 2) NOT NULL,
    payment_mode    VARCHAR(24),
    reference_id    VARCHAR(80),
    note            VARCHAR(500),
    actor_user_id   BIGINT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_party_entry_type CHECK (entry_type IN ('OPENING', 'DEBIT_BILL', 'CREDIT_PAYMENT', 'CREDIT_NOTE')),
    CONSTRAINT chk_party_entry_amount CHECK (amount >= 0)
);

CREATE INDEX IF NOT EXISTS idx_party_entries_party_created
    ON wholesale_party_entries (party_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_party_entries_store_created
    ON wholesale_party_entries (store_id, created_at DESC);
