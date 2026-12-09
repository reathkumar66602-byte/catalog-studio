-- Unify referral & one-time reward coupons, add DB-driven ON/OFF feature toggles,
-- and remove legacy display-only featured client promo tables.

DROP TABLE IF EXISTS client_promo_codes CASCADE;
DROP TABLE IF EXISTS clients CASCADE;

CREATE TABLE IF NOT EXISTS coupon_program_settings (
    id                        BIGSERIAL PRIMARY KEY,
    settings_key              VARCHAR(40)    NOT NULL UNIQUE DEFAULT 'default',
    referral_program_enabled  BOOLEAN        NOT NULL DEFAULT TRUE,
    signup_coupon_enabled     BOOLEAN        NOT NULL DEFAULT TRUE,
    checkout_coupons_enabled  BOOLEAN        NOT NULL DEFAULT TRUE,
    landing_discounts_enabled BOOLEAN        NOT NULL DEFAULT TRUE,
    referral_reward_type      VARCHAR(20)    NOT NULL DEFAULT 'PERCENT',
    referral_reward_value     NUMERIC(10, 2) NOT NULL DEFAULT 20.00,
    referral_max_discount     NUMERIC(10, 2),
    referral_expiry_days      INTEGER,
    updated_by_user_id        BIGINT,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_coupon_reward_type CHECK (referral_reward_type IN ('PERCENT', 'FIXED')),
    CONSTRAINT chk_coupon_reward_value CHECK (referral_reward_value >= 0)
);

INSERT INTO coupon_program_settings (
    settings_key,
    referral_program_enabled,
    signup_coupon_enabled,
    checkout_coupons_enabled,
    landing_discounts_enabled,
    referral_reward_type,
    referral_reward_value
)
SELECT 'default', TRUE, TRUE, TRUE, TRUE, 'PERCENT', 20.00
WHERE NOT EXISTS (
    SELECT 1 FROM coupon_program_settings WHERE settings_key = 'default'
);

ALTER TABLE referrals
    ADD COLUMN IF NOT EXISTS status           VARCHAR(24) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    ADD COLUMN IF NOT EXISTS rewarded_at      TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS reward_coupon_id BIGINT;

CREATE UNIQUE INDEX IF NOT EXISTS uq_referrals_referred_user ON referrals (referred_user_id);
CREATE INDEX IF NOT EXISTS idx_referrals_referrer_created ON referrals (referrer_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_referral_codes_user ON referral_codes (user_id);

CREATE TABLE IF NOT EXISTS user_reward_coupons (
    id                 BIGSERIAL PRIMARY KEY,
    uuid               UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    owner_user_id      BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    referral_id        BIGINT         REFERENCES referrals (id) ON DELETE SET NULL,
    code               VARCHAR(40)    NOT NULL UNIQUE,
    discount_type      VARCHAR(20)    NOT NULL,
    discount_value     NUMERIC(10, 2) NOT NULL,
    max_discount       NUMERIC(10, 2),
    status             VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    reserved_for_order VARCHAR(120),
    reserved_at        TIMESTAMPTZ,
    used_at            TIMESTAMPTZ,
    used_payment_type  VARCHAR(32),
    used_reference     VARCHAR(120),
    discount_applied   NUMERIC(10, 2),
    expires_at         TIMESTAMPTZ,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_reward_coupon_type CHECK (discount_type IN ('PERCENT', 'FIXED')),
    CONSTRAINT chk_reward_coupon_value CHECK (discount_value > 0),
    CONSTRAINT chk_reward_coupon_status CHECK (status IN ('ACTIVE', 'RESERVED', 'USED', 'EXPIRED', 'REVOKED'))
);

CREATE INDEX IF NOT EXISTS idx_reward_coupons_owner_status ON user_reward_coupons (owner_user_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reward_coupons_code_upper ON user_reward_coupons (upper(code));

ALTER TABLE promo_campaign_payments
    ADD COLUMN IF NOT EXISTS coupon_code     VARCHAR(40),
    ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(10, 2) NOT NULL DEFAULT 0;
