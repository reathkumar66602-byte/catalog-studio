-- Default 3 staff seats per store (owner is not counted). Extra seats need an admin request.

ALTER TABLE wholesale_stores
    ADD COLUMN IF NOT EXISTS staff_seat_limit INT NOT NULL DEFAULT 3;

UPDATE wholesale_stores s
SET staff_seat_limit = GREATEST(
    3,
    (
        SELECT COUNT(*)
        FROM wholesale_store_members m
        WHERE m.store_id = s.id
          AND m.role <> 'OWNER'
          AND m.status IN ('INVITED', 'ACTIVE')
    )
)
WHERE staff_seat_limit < 3
   OR staff_seat_limit < (
        SELECT COUNT(*)
        FROM wholesale_store_members m
        WHERE m.store_id = s.id
          AND m.role <> 'OWNER'
          AND m.status IN ('INVITED', 'ACTIVE')
   );

ALTER TABLE wholesale_stores DROP CONSTRAINT IF EXISTS chk_wholesale_stores_staff_seat_limit;
ALTER TABLE wholesale_stores
    ADD CONSTRAINT chk_wholesale_stores_staff_seat_limit CHECK (staff_seat_limit >= 1 AND staff_seat_limit <= 200);

CREATE TABLE IF NOT EXISTS wholesale_store_seat_requests (
    id                  BIGSERIAL PRIMARY KEY,
    uuid                UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    store_id            BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    requested_by        BIGINT NOT NULL,
    extra_seats         INT NOT NULL,
    note                VARCHAR(1000),
    status              VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    admin_note          VARCHAR(1000),
    amount_inr          NUMERIC(12, 2),
    payment_order_id    VARCHAR(80),
    payment_expires_at  TIMESTAMPTZ,
    contacted_at        TIMESTAMPTZ,
    paid_at             TIMESTAMPTZ,
    fulfilled_at        TIMESTAMPTZ,
    reviewed_by         BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wholesale_store_seat_requests_extra CHECK (extra_seats >= 1 AND extra_seats <= 50),
    CONSTRAINT chk_wholesale_store_seat_requests_status CHECK (
        status IN ('PENDING', 'CONTACTED', 'PAYMENT_SENT', 'PAID', 'FULFILLED', 'REJECTED', 'EXPIRED')
    )
);

CREATE INDEX IF NOT EXISTS idx_wholesale_store_seat_requests_store
    ON wholesale_store_seat_requests (store_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_wholesale_store_seat_requests_status
    ON wholesale_store_seat_requests (status, created_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_wholesale_store_seat_requests_open
    ON wholesale_store_seat_requests (store_id)
    WHERE status IN ('PENDING', 'CONTACTED', 'PAYMENT_SENT', 'PAID');
