-- Cashfree refund tracking for rejected / cancelled paid promo campaigns.

ALTER TABLE promo_campaign_payments
    DROP CONSTRAINT IF EXISTS chk_promo_pay_status;

ALTER TABLE promo_campaign_payments
    ADD CONSTRAINT chk_promo_pay_status CHECK (status IN (
        'CREATED', 'SENT', 'PAID', 'EXPIRED', 'FAILED', 'CANCELLED',
        'REFUND_PENDING', 'REFUNDED', 'REFUND_FAILED'
    ));

ALTER TABLE promo_campaign_payments
    ADD COLUMN IF NOT EXISTS refund_id VARCHAR(80),
    ADD COLUMN IF NOT EXISTS refund_amount_inr NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS refund_status VARCHAR(40),
    ADD COLUMN IF NOT EXISTS refunded_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS refund_note TEXT,
    ADD COLUMN IF NOT EXISTS gateway_refund_id VARCHAR(120);

CREATE UNIQUE INDEX IF NOT EXISTS uq_promo_pay_refund_id
    ON promo_campaign_payments (refund_id)
    WHERE refund_id IS NOT NULL;
