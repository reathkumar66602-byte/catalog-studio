-- Expand integrations monitor from 9 ops-critical vendors to the full 19 inventory.
-- Existing rows keep balances / renewals; new rows seed with defaults.

UPDATE third_party_integration
SET display_name = 'ZeptoMail',
    description = 'Zoho ZeptoMail transactional API (OTP, billing, support bulk).',
    updated_at = NOW()
WHERE service_key = 'zeptomail'
  AND display_name LIKE 'ZeptoMail%';

INSERT INTO third_party_integration (
    service_key, display_name, vendor, category, description,
    menu_features, microservices, portal_url, docs_url,
    wallet_currency, warning_threshold, critical_threshold, sort_order
) VALUES
(
    'gemini',
    'Google Gemini',
    'Google',
    'AI',
    'Alternate AI provider for vision / support chat (AI_PROVIDER=gemini).',
    '[{"label":"Shoot","path":"/shoot"},{"label":"Support AI","path":"/admin/support-tickets"}]'::jsonb,
    '["platform-api","support-service"]'::jsonb,
    'https://aistudio.google.com/app/apikey',
    'https://ai.google.dev/gemini-api/docs',
    'USD', 20.00, 5.00, 15
),
(
    'zoho_mail',
    'Zoho Mail (SMTP)',
    'Zoho',
    'Email',
    'Primary SMTP mailbox for transactional mail when MAIL_PROVIDER=zoho/gmail.',
    '[{"label":"Auth / OTP emails","path":"/login"},{"label":"Email templates","path":"/settings/email-templates"},{"label":"Support","path":"/support"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://mail.zoho.in/',
    'https://www.zoho.com/mail/help/',
    'INR', 500.00, 100.00, 35
),
(
    'google_maps',
    'Google Maps',
    'Google',
    'Geo',
    'Address / maps API key for billing and location UX.',
    '[{"label":"Billing address","path":"/billing-address"},{"label":"Settings","path":"/settings"}]'::jsonb,
    '["platform-api","catalog-studio-dashboard"]'::jsonb,
    'https://console.cloud.google.com/google/maps-apis',
    'https://developers.google.com/maps/documentation',
    'USD', 25.00, 5.00, 42
),
(
    'google_oauth',
    'Google OAuth',
    'Google',
    'Auth',
    'Sign-in with Google (OAuth client id).',
    '[{"label":"Login","path":"/login"},{"label":"Settings","path":"/settings"}]'::jsonb,
    '["platform-api","catalog-studio-dashboard"]'::jsonb,
    'https://console.cloud.google.com/apis/credentials',
    'https://developers.google.com/identity/protocols/oauth2',
    'USD', NULL, NULL, 44
),
(
    'gcp_cloud',
    'Google Cloud (Billing / BigQuery)',
    'Google',
    'Infrastructure',
    'GCP hosting cost dashboard — Billing Budgets + BigQuery export.',
    '[{"label":"Cloud cost","path":"/admin/cloud-cost"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://console.cloud.google.com/billing',
    'https://cloud.google.com/billing/docs',
    'INR', 5000.00, 1000.00, 46
),
(
    'flipkart',
    'Flipkart Partner OMS',
    'Flipkart',
    'Marketplace',
    'Flipkart API Partner app — orders / listings OAuth.',
    '[{"label":"Order Manager (OMS)","path":"/orders"},{"label":"Marketplaces","path":"/marketplaces"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://www.partner.flipkart.com/',
    'https://seller.flipkart.com/',
    'INR', NULL, NULL, 65
),
(
    'amazon',
    'Amazon SP-API',
    'Amazon',
    'Marketplace',
    'Amazon Selling Partner API — LWA + seller OAuth.',
    '[{"label":"Order Manager (OMS)","path":"/orders"},{"label":"Marketplaces","path":"/marketplaces"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://solutionproviderportal.amazon.com/',
    'https://developer-docs.amazon.com/sp-api/',
    'INR', NULL, NULL, 66
),
(
    'myntra',
    'Myntra PPMP',
    'Myntra',
    'Marketplace',
    'Myntra partner MMIP API (merchant id + secret).',
    '[{"label":"Order Manager (OMS)","path":"/orders"},{"label":"Marketplaces","path":"/marketplaces"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://partners.myntra.com/',
    'https://apis.myntra.com',
    'INR', NULL, NULL, 68
),
(
    'delhivery',
    'Delhivery',
    'Delhivery',
    'Logistics',
    'Direct Delhivery waybill path from OMS (beyond marketplace labels).',
    '[{"label":"Order Manager · Courier","path":"/orders"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://www.delhivery.com/',
    'https://one.delhivery.com/',
    'INR', 1000.00, 200.00, 85
),
(
    'razorpay',
    'Razorpay',
    'Razorpay',
    'Payments',
    'Alternate payment provider stub — Cashfree is the live gateway today.',
    '[{"label":"Subscription","path":"/subscription"},{"label":"Admin payments","path":"/admin/payments"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://dashboard.razorpay.com/',
    'https://razorpay.com/docs/',
    'INR', 5000.00, 1000.00, 55
)
ON CONFLICT (service_key) DO NOTHING;
