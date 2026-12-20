-- GCP payment receipts and remaining-balance snapshot for the Cloud Cost admin page.
-- Google Cloud Billing export has invoice totals, but not payment history or payments-account balance.

CREATE TABLE IF NOT EXISTS gcp_cloud_payment (
    id BIGSERIAL PRIMARY KEY,
    paid_on DATE NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    method VARCHAR(40) NOT NULL DEFAULT 'OTHER',
    reference VARCHAR(120) NOT NULL DEFAULT '',
    notes TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_gcp_cloud_payment_paid_on
    ON gcp_cloud_payment (paid_on DESC, id DESC);

CREATE TABLE IF NOT EXISTS gcp_cloud_billing_balance (
    id INTEGER PRIMARY KEY,
    remaining_balance NUMERIC(14, 2),
    as_of DATE,
    notes TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO gcp_cloud_billing_balance (id, remaining_balance, as_of, notes, updated_at)
VALUES (1, NULL, NULL, '', NOW())
ON CONFLICT (id) DO NOTHING;
