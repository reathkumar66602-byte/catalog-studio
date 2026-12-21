-- Store staff add-on: every wholesale-store plan includes 3 staff users.
-- Extra packs are sold from the Subscription page. Price is admin-configurable.

ALTER TABLE billing_settings
    ADD COLUMN IF NOT EXISTS store_staff_addon_price_inr NUMERIC(12, 2) NOT NULL DEFAULT 499.00;

ALTER TABLE billing_settings
    ADD COLUMN IF NOT EXISTS store_staff_addon_seats INT NOT NULL DEFAULT 3;

ALTER TABLE billing_settings
    DROP CONSTRAINT IF EXISTS chk_billing_store_staff_addon_price;
ALTER TABLE billing_settings
    ADD CONSTRAINT chk_billing_store_staff_addon_price CHECK (store_staff_addon_price_inr >= 0);

ALTER TABLE billing_settings
    DROP CONSTRAINT IF EXISTS chk_billing_store_staff_addon_seats;
ALTER TABLE billing_settings
    ADD CONSTRAINT chk_billing_store_staff_addon_seats CHECK (store_staff_addon_seats BETWEEN 1 AND 50);

UPDATE subscription_plans
SET features_json = COALESCE(features_json, '{}'::jsonb) || '{"storeStaffUsers": 3}'::jsonb
WHERE name LIKE 'SUPPLIER%'
   OR name IN ('BUSINESS_HALF_YEARLY', 'BUSINESS_YEARLY')
   OR COALESCE(features_json ->> 'wholesaleSupplier', '') IN ('true', 't');

ALTER TABLE store_seat_payments
    ALTER COLUMN request_uuid DROP NOT NULL;

ALTER TABLE store_seat_payments
    ADD COLUMN IF NOT EXISTS kind VARCHAR(16) NOT NULL DEFAULT 'REQUEST';

ALTER TABLE store_seat_payments
    DROP CONSTRAINT IF EXISTS chk_store_seat_payments_kind;
ALTER TABLE store_seat_payments
    ADD CONSTRAINT chk_store_seat_payments_kind CHECK (kind IN ('REQUEST', 'ADDON'));

ALTER TABLE store_seat_payments
    DROP CONSTRAINT IF EXISTS chk_store_seat_payments_request;
ALTER TABLE store_seat_payments
    ADD CONSTRAINT chk_store_seat_payments_request CHECK (
        (kind = 'REQUEST' AND request_uuid IS NOT NULL)
        OR (kind = 'ADDON' AND request_uuid IS NULL)
    );

CREATE UNIQUE INDEX IF NOT EXISTS uq_store_seat_payments_open_addon
    ON store_seat_payments (owner_user_id)
    WHERE kind = 'ADDON' AND status IN ('CREATED', 'SENT');
