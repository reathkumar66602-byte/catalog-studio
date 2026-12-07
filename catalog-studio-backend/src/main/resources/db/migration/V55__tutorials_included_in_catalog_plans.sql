-- Ecommerce tutorials are complimentary with Catalog Studio seller / supplier / PRO+ plans.
-- Retire the standalone Tutorials SKU from the public plan list.

UPDATE subscription_plans
SET status = 'INACTIVE'
WHERE name LIKE 'TUTORIAL_%';

UPDATE subscription_plans
SET features_json = COALESCE(features_json, '{}'::jsonb) || '{
  "ecommerceTutorials": true
}'::jsonb
WHERE status = 'ACTIVE'
  AND name NOT LIKE 'TUTORIAL_%';
