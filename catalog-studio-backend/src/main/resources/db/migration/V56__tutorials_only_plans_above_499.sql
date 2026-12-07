-- Ecommerce tutorials are complimentary only on Catalog Studio plans priced above ₹499.

UPDATE subscription_plans
SET features_json = COALESCE(features_json, '{}'::jsonb) - 'ecommerceTutorials'
WHERE price IS NULL OR price <= 499;

UPDATE subscription_plans
SET features_json = COALESCE(features_json, '{}'::jsonb) || '{
  "ecommerceTutorials": true
}'::jsonb
WHERE status = 'ACTIVE'
  AND price > 499
  AND name NOT LIKE 'TUTORIAL_%';
