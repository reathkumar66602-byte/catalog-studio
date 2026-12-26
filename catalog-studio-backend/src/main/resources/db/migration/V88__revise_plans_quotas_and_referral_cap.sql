-- Revise subscription plans for sustainable OpenAI/GCP unit economics,
-- add BASIC_PLUS (₹99/mo) alongside BASIC (₹49/mo Label Crop + Calculator + 1 shoot photo),
-- add monthly quota tracking column & indexes, and set a ₹500 default referral max-discount cap
-- (editable anytime in Admin → Coupons & Referrals).

-- 1. Quota tracking column & indexes for fast, race-safe monthly usage checks.
ALTER TABLE product_shoots
    ADD COLUMN IF NOT EXISTS planned_photos INT NOT NULL DEFAULT 1;

UPDATE product_shoots s
SET planned_photos = GREATEST(
        1,
        COALESCE(
                (SELECT COUNT(*)::int
                 FROM product_shoot_images i
                 WHERE i.shoot_id = s.id AND i.is_generated = TRUE),
                1
        )
)
WHERE s.status IN ('COMPLETED', 'PARTIAL');

CREATE INDEX IF NOT EXISTS idx_product_shoot_images_generated
    ON product_shoot_images (shoot_id)
    WHERE is_generated = TRUE;

CREATE INDEX IF NOT EXISTS idx_product_analysis_user_created_status
    ON product_analysis (user_id, created_at DESC, status);

-- 2. Revised Seller plans (OpenAI shoot COGS kept sustainable across every tier).
-- BASIC (₹49/mo): Label Crop + Calculator + 1 shoot photo.
UPDATE subscription_plans
SET
    price = 49.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Basic",
      "group": "seller",
      "termMonths": 1,
      "badge": "Label & Tools",
      "monthlyAiAnalyses": 5,
      "monthlyShootPhotos": 1,
      "monthlyTrendingProducts": 50,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'BASIC';

-- BASIC_PLUS (₹99/mo): Entry AI Shoot + Autofill plan (4 shoot photos).
INSERT INTO subscription_plans (name, price, billing_cycle, features_json, status)
VALUES (
    'BASIC_PLUS',
    99.00,
    'MONTHLY',
    '{
      "displayName": "Basic Plus",
      "group": "seller",
      "termMonths": 1,
      "monthlyAiAnalyses": 15,
      "monthlyShootPhotos": 4,
      "monthlyTrendingProducts": 120,
      "products": 100,
      "extensionDevices": 1,
      "teamMembers": 1,
      "marketplaces": ["MEESHO", "AMAZON", "FLIPKART"],
      "labelTools": ["FLIPKART", "MEESHO"],
      "labelCrop": "Unlimited label crop"
    }'::jsonb,
    'ACTIVE'
)
ON CONFLICT (name) DO UPDATE
SET
    price = EXCLUDED.price,
    billing_cycle = EXCLUDED.billing_cycle,
    features_json = COALESCE(subscription_plans.features_json, '{}'::jsonb) || EXCLUDED.features_json,
    status = 'ACTIVE';

-- PLUS (₹199/mo)
UPDATE subscription_plans
SET
    price = 199.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Plus",
      "group": "seller",
      "termMonths": 1,
      "monthlyAiAnalyses": 30,
      "monthlyShootPhotos": 10,
      "monthlyTrendingProducts": 250,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'PLUS';

-- STARTER (₹299/mo): Fixes inverted AI ladder and keeps shoot COGS <= 27%.
UPDATE subscription_plans
SET
    price = 299.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Starter",
      "group": "seller",
      "termMonths": 1,
      "monthlyAiAnalyses": 45,
      "monthlyShootPhotos": 20,
      "monthlyTrendingProducts": 500,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'STARTER';

-- SHOOT (₹349/mo): Revised from 100 → 45 shoot photos so margin stays ~45-50% instead of negative.
UPDATE subscription_plans
SET
    price = 349.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Photo Shoot",
      "group": "seller",
      "termMonths": 1,
      "badge": "Shoot focused",
      "monthlyAiAnalyses": 5,
      "monthlyShootPhotos": 45,
      "monthlyTrendingProducts": 25,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'SHOOT';

-- PRO (₹499/mo): 35 shoot photos (~28% COGS), 80 AI analyses.
UPDATE subscription_plans
SET
    price = 499.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Pro",
      "group": "seller",
      "termMonths": 1,
      "monthlyAiAnalyses": 80,
      "monthlyShootPhotos": 35,
      "monthlyTrendingProducts": 1500,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'PRO';

-- BUSINESS (₹999/mo): 65 shoot photos (~26% COGS), 200 AI analyses, tutorials included.
UPDATE subscription_plans
SET
    price = 999.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "Business",
      "group": "seller",
      "termMonths": 1,
      "monthlyAiAnalyses": 200,
      "monthlyShootPhotos": 65,
      "monthlyTrendingProducts": 4000,
      "ecommerceTutorials": true,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'BUSINESS';

-- PRO+ (₹1,499/mo): Clear monthly cap (100 shoot photos, 400 AI) instead of uncapped unlimitedAccess.
UPDATE subscription_plans
SET
    price = 1499.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "PRO+",
      "group": "pro_plus",
      "termMonths": 1,
      "unlimitedAccess": false,
      "monthlyAiAnalyses": 400,
      "monthlyShootPhotos": 100,
      "monthlyTrendingProducts": 5000,
      "ecommerceTutorials": true,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'PRO_PLUS';

-- BUSINESS_HALF_YEARLY (₹7,499 / 6 months ≈ ₹1,250/mo): 90 shoot photos/mo (~29% COGS).
UPDATE subscription_plans
SET
    price = 7499.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "BUSINESS",
      "group": "business_term",
      "termMonths": 6,
      "unlimitedAccess": false,
      "monthlyAiAnalyses": 400,
      "monthlyShootPhotos": 90,
      "monthlyTrendingProducts": 5000,
      "ecommerceTutorials": true,
      "wholesaleSupplier": true,
      "storeStaffUsers": 3,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'BUSINESS_HALF_YEARLY';

-- BUSINESS_YEARLY (₹12,499 / year ≈ ₹1,042/mo): 80 shoot photos/mo (~31% COGS).
UPDATE subscription_plans
SET
    price = 12499.00,
    status = 'ACTIVE',
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "displayName": "BUSINESS",
      "group": "business_term",
      "termMonths": 12,
      "badge": "Best value",
      "unlimitedAccess": false,
      "monthlyAiAnalyses": 400,
      "monthlyShootPhotos": 80,
      "monthlyTrendingProducts": 5000,
      "ecommerceTutorials": true,
      "wholesaleSupplier": true,
      "storeStaffUsers": 3,
      "labelCrop": "Unlimited label crop"
    }'::jsonb
WHERE name = 'BUSINESS_YEARLY';

-- SUPPLIER plans (₹449/qtr, ₹749/6m, ₹1,199/yr): 5 shoot photos/mo keeps every term profitable
-- alongside GST wholesale store + 3 store staff users.
UPDATE subscription_plans
SET
    features_json = COALESCE(features_json, '{}'::jsonb) || '{
      "monthlyAiAnalyses": 40,
      "monthlyShootPhotos": 5,
      "monthlyTrendingProducts": 200,
      "storeStaffUsers": 3
    }'::jsonb
WHERE name IN ('SUPPLIER_QUARTERLY', 'SUPPLIER_HALF_YEARLY', 'SUPPLIER_YEARLY');

-- 3. Default ₹2,000 max-discount safety cap on 50% referral coupons.
-- Protects high-ticket yearly plans, WhatsApp promo campaigns (Meta out-of-pocket fees),
-- and large third-party wholesale store orders while giving full 50% off on all plans up to ₹4,000.
-- Admin can edit or remove this cap anytime under Admin → Coupons & Referrals.
ALTER TABLE coupon_program_settings
    ALTER COLUMN referral_max_discount SET DEFAULT 2000.00;

UPDATE coupon_program_settings
SET referral_max_discount = 2000.00,
    updated_at = NOW()
WHERE settings_key = 'default'
  AND (referral_max_discount IS NULL OR referral_max_discount = 500.00);

UPDATE user_reward_coupons
SET max_discount = 2000.00,
    updated_at = NOW()
WHERE status = 'ACTIVE'
  AND referral_id IS NOT NULL
  AND discount_type = 'PERCENT'
  AND (max_discount IS NULL OR max_discount = 500.00)
  AND (expires_at IS NULL OR expires_at > NOW());
