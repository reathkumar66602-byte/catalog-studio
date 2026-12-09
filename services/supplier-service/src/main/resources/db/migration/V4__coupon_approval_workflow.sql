-- Add admin approval workflow for supplier-raised coupons, per-buyer 1-time enforcement,
-- and cross-service platform referral reward coupon redemption tracking.

ALTER TABLE wholesale_coupons
    ADD COLUMN IF NOT EXISTS approval_status     VARCHAR(24) NOT NULL DEFAULT 'PENDING_APPROVAL',
    ADD COLUMN IF NOT EXISTS reviewed_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS reviewed_at         TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS rejection_reason    VARCHAR(500),
    ADD COLUMN IF NOT EXISTS one_time_per_buyer  BOOLEAN     NOT NULL DEFAULT TRUE;

-- Existing coupons created prior to this migration remain approved so nothing breaks.
UPDATE wholesale_coupons
SET approval_status = 'APPROVED'
WHERE approval_status = 'PENDING_APPROVAL'
  AND created_at < NOW();

CREATE INDEX IF NOT EXISTS idx_wholesale_coupons_approval
    ON wholesale_coupons (approval_status, active, created_at DESC);

ALTER TABLE wholesale_coupon_redemptions
    ALTER COLUMN coupon_id DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS buyer_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS coupon_source VARCHAR(24) NOT NULL DEFAULT 'SUPPLIER_STORE',
    ADD COLUMN IF NOT EXISTS coupon_code   VARCHAR(40);

CREATE INDEX IF NOT EXISTS idx_redemptions_coupon_buyer
    ON wholesale_coupon_redemptions (coupon_id, buyer_user_id);
