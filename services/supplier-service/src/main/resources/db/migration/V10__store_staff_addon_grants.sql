-- Idempotent grants when a store owner buys the Subscription add-on pack.

CREATE TABLE IF NOT EXISTS wholesale_store_seat_grants (
    id           BIGSERIAL PRIMARY KEY,
    order_id     VARCHAR(80) NOT NULL UNIQUE,
    store_id     BIGINT NOT NULL REFERENCES wholesale_stores (id),
    extra_seats  INT NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wholesale_store_seat_grants_extra CHECK (extra_seats >= 1 AND extra_seats <= 50)
);

CREATE INDEX IF NOT EXISTS idx_wholesale_store_seat_grants_store
    ON wholesale_store_seat_grants (store_id, created_at DESC);
