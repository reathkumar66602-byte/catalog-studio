-- Increase referral reward coupon discount from 20% to 50% across all payment types,
-- and add coupon/discount tracking columns to store_seat_payments.

ALTER TABLE coupon_program_settings
    ALTER COLUMN referral_reward_value SET DEFAULT 50.00;

UPDATE coupon_program_settings
SET referral_reward_type = 'PERCENT',
    referral_reward_value = 50.00,
    updated_at = NOW()
WHERE settings_key = 'default'
  AND referral_reward_type = 'PERCENT'
  AND referral_reward_value = 20.00;

-- Upgrade existing unused, unexpired 20% referral reward coupons to 50%.
-- Never modifies USED, RESERVED, EXPIRED, or REVOKED rows so invoices and active checkouts stay intact.
UPDATE user_reward_coupons
SET discount_value = 50.00,
    updated_at = NOW()
WHERE status = 'ACTIVE'
  AND referral_id IS NOT NULL
  AND discount_type = 'PERCENT'
  AND discount_value = 20.00
  AND (expires_at IS NULL OR expires_at > NOW());

-- Keep referral_codes rows consistent with the updated 50% reward rate.
UPDATE referral_codes
SET discount_value = 50.00
WHERE discount_type = 'PERCENT'
  AND discount_value = 20.00;

UPDATE referral_codes
SET description = 'Launch referral: 50% off first month + 14-day Pro trial'
WHERE code = 'ABC2026'
  AND description LIKE '%20% off%';

-- Support referral / reward coupon discounts on store staff seat payments as well.
ALTER TABLE store_seat_payments
    ADD COLUMN IF NOT EXISTS base_amount_inr NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS coupon_code     VARCHAR(40),
    ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0;

UPDATE store_seat_payments
SET base_amount_inr = amount_inr
WHERE base_amount_inr IS NULL;
