-- Enterprise wholesale order lifecycle: payment proof, dispatch, return/exchange/refund, OTP, policies.

ALTER TABLE wholesale_stores
    ADD COLUMN IF NOT EXISTS return_policy_title VARCHAR(160),
    ADD COLUMN IF NOT EXISTS return_policy_description TEXT,
    ADD COLUMN IF NOT EXISTS exchange_policy_title VARCHAR(160),
    ADD COLUMN IF NOT EXISTS exchange_policy_description TEXT;

ALTER TABLE wholesale_orders
    ALTER COLUMN status TYPE VARCHAR(40);

ALTER TABLE wholesale_orders DROP CONSTRAINT IF EXISTS chk_wholesale_orders_status;
ALTER TABLE wholesale_orders ADD CONSTRAINT chk_wholesale_orders_status CHECK (
    status IN (
        'PLACED',
        'ACCEPTED',
        'REJECTED',
        'CANCELLED',
        'PAYMENT_SUBMITTED',
        'READY_FOR_DISPATCH',
        'DISPATCHED',
        'RETURN_REQUESTED',
        'RETURN_IN_TRANSIT',
        'RETURN_RECEIVED',
        'PRODUCT_CHECKING',
        'REFUND_INITIATED',
        'REFUNDED',
        'EXCHANGE_REQUESTED',
        'EXCHANGE_IN_TRANSIT',
        'EXCHANGE_RECEIVED',
        'EXCHANGE_CHECKING',
        'EXCHANGE_ACCEPTED',
        'EXCHANGE_READY_TO_SHIP',
        'EXCHANGE_DISPATCHED',
        'FULFILLED'
    )
);

ALTER TABLE wholesale_orders
    ADD COLUMN IF NOT EXISTS estimated_dispatch_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS payment_confirmation_note TEXT,
    ADD COLUMN IF NOT EXISTS payment_receipt_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS payment_receipt_storage_key VARCHAR(255),
    ADD COLUMN IF NOT EXISTS payment_submitted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS courier_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS courier_tracking_number VARCHAR(120),
    ADD COLUMN IF NOT EXISTS courier_tracking_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS dispatched_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS return_type VARCHAR(20),
    ADD COLUMN IF NOT EXISTS return_reason TEXT,
    ADD COLUMN IF NOT EXISTS return_courier_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS return_tracking_number VARCHAR(120),
    ADD COLUMN IF NOT EXISTS return_tracking_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS return_shipped_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS return_received_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS product_check_result VARCHAR(20),
    ADD COLUMN IF NOT EXISTS product_check_note TEXT,
    ADD COLUMN IF NOT EXISTS product_checked_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS refund_initiated_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS refunded_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS refund_note TEXT,
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_account_name VARCHAR(160),
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_account_number VARCHAR(40),
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_ifsc VARCHAR(20),
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_branch VARCHAR(120),
    ADD COLUMN IF NOT EXISTS buyer_refund_bank_verified_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS exchange_courier_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS exchange_tracking_number VARCHAR(120),
    ADD COLUMN IF NOT EXISTS exchange_tracking_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS exchange_dispatched_at TIMESTAMPTZ;

ALTER TABLE wholesale_orders DROP CONSTRAINT IF EXISTS chk_wholesale_orders_return_type;
ALTER TABLE wholesale_orders ADD CONSTRAINT chk_wholesale_orders_return_type CHECK (
    return_type IS NULL OR return_type IN ('RETURN', 'EXCHANGE', 'CANCEL')
);

ALTER TABLE wholesale_orders DROP CONSTRAINT IF EXISTS chk_wholesale_orders_check_result;
ALTER TABLE wholesale_orders ADD CONSTRAINT chk_wholesale_orders_check_result CHECK (
    product_check_result IS NULL OR product_check_result IN ('PASSED', 'FAILED')
);

CREATE TABLE IF NOT EXISTS wholesale_otp_challenges (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    purpose         VARCHAR(40) NOT NULL,
    principal_type  VARCHAR(20) NOT NULL,
    principal_id    BIGINT NOT NULL,
    email           VARCHAR(255) NOT NULL,
    code_hash       VARCHAR(128) NOT NULL,
    payload_hash    VARCHAR(128),
    order_id        BIGINT REFERENCES wholesale_orders (id) ON DELETE CASCADE,
    store_id        BIGINT REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    attempts        INT NOT NULL DEFAULT 0,
    max_attempts    INT NOT NULL DEFAULT 5,
    expires_at      TIMESTAMPTZ NOT NULL,
    consumed_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wholesale_otp_purpose CHECK (
        purpose IN ('SUPPLIER_BANK_UPDATE', 'BUYER_REFUND_BANK')
    ),
    CONSTRAINT chk_wholesale_otp_principal CHECK (
        principal_type IN ('USER')
    )
);

CREATE INDEX IF NOT EXISTS idx_wholesale_otp_principal
    ON wholesale_otp_challenges (principal_type, principal_id, purpose, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_wholesale_otp_order
    ON wholesale_otp_challenges (order_id, purpose, created_at DESC);

CREATE TABLE IF NOT EXISTS wholesale_order_status_history (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    order_id        BIGINT NOT NULL REFERENCES wholesale_orders (id) ON DELETE CASCADE,
    from_status     VARCHAR(40),
    to_status       VARCHAR(40) NOT NULL,
    actor_user_id   BIGINT,
    actor_role      VARCHAR(20),
    note            TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_wholesale_order_status_history_order
    ON wholesale_order_status_history (order_id, created_at ASC);
