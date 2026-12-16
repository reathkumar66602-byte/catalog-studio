-- Super-admin control plane for third-party vendor subscriptions & prepaid balances.
-- Runtime credential status is derived from env; balances / renewals are ops-maintained.

CREATE TABLE IF NOT EXISTS third_party_integration (
    id              BIGSERIAL PRIMARY KEY,
    service_key     VARCHAR(64)  NOT NULL UNIQUE,
    display_name    VARCHAR(120) NOT NULL,
    vendor          VARCHAR(120) NOT NULL,
    category        VARCHAR(64)  NOT NULL,
    description     TEXT         NOT NULL DEFAULT '',
    menu_features   JSONB        NOT NULL DEFAULT '[]'::jsonb,
    microservices   JSONB        NOT NULL DEFAULT '[]'::jsonb,
    portal_url      VARCHAR(512) NOT NULL DEFAULT '',
    docs_url        VARCHAR(512) NOT NULL DEFAULT '',
    wallet_balance  NUMERIC(14, 2),
    wallet_currency VARCHAR(8)   NOT NULL DEFAULT 'INR',
    warning_threshold  NUMERIC(14, 2),
    critical_threshold NUMERIC(14, 2),
    subscription_ends_on DATE,
    notes           TEXT         NOT NULL DEFAULT '',
    sort_order      INTEGER      NOT NULL DEFAULT 100,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    last_reviewed_at TIMESTAMPTZ,
    updated_by_user_id BIGINT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_third_party_integration_active_sort
    ON third_party_integration (active, sort_order);

INSERT INTO third_party_integration (
    service_key, display_name, vendor, category, description,
    menu_features, microservices, portal_url, docs_url,
    wallet_currency, warning_threshold, critical_threshold, sort_order
) VALUES
(
    'openai',
    'OpenAI',
    'OpenAI',
    'AI',
    'Vision listings, shoot edits, embeddings for support RAG.',
    '[{"label":"Shoot","path":"/shoot"},{"label":"Analysis","path":"/analysis"},{"label":"Trending AI lookup","path":"/trending"},{"label":"Support AI / RAG","path":"/admin/support-tickets"}]'::jsonb,
    '["platform-api","support-service"]'::jsonb,
    'https://platform.openai.com/usage',
    'https://platform.openai.com/docs',
    'USD', 20.00, 5.00, 10
),
(
    'meta_whatsapp',
    'Meta WhatsApp Cloud API',
    'Meta',
    'Messaging',
    'WhatsApp OTP and promotional / carousel campaigns.',
    '[{"label":"Users · Campaigns","path":"/admin/users"},{"label":"Promo campaigns","path":"/promo-campaigns"},{"label":"Login OTP","path":"/login"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://business.facebook.com/wa/manage/home/',
    'https://developers.facebook.com/docs/whatsapp/cloud-api',
    'USD', 25.00, 5.00, 20
),
(
    'msg91',
    'MSG91 SMS',
    'MSG91 / TrueConnect',
    'Messaging',
    'India DLT SMS for campaigns and OTP.',
    '[{"label":"Users · Campaigns","path":"/admin/users"},{"label":"Promo campaigns","path":"/promo-campaigns"},{"label":"Login OTP","path":"/login"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://control.msg91.com/',
    'https://docs.msg91.com/',
    'INR', 1000.00, 200.00, 30
),
(
    'zeptomail',
    'ZeptoMail / Zoho Mail',
    'Zoho',
    'Email',
    'Transactional email (OTP, billing, support) via ZeptoMail or Zoho SMTP.',
    '[{"label":"Auth / OTP emails","path":"/login"},{"label":"Subscription receipts","path":"/subscription"},{"label":"Email templates","path":"/settings/email-templates"},{"label":"Support","path":"/support"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://zeptomail.zoho.in/',
    'https://www.zoho.com/zeptomail/help/',
    'INR', 500.00, 100.00, 40
),
(
    'cashfree',
    'Cashfree Payments',
    'Cashfree',
    'Payments',
    'Subscription and promo-campaign payment links + webhooks.',
    '[{"label":"Subscription","path":"/subscription"},{"label":"Admin payments","path":"/admin/payments"},{"label":"Promo campaign payments","path":"/promo-campaigns/payments"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://merchant.cashfree.com/',
    'https://docs.cashfree.com/docs',
    'INR', 5000.00, 1000.00, 50
),
(
    'tingily',
    'Tingily (Meesho trending)',
    'Tingily',
    'Data',
    'Meesho trending product feed for sellers.',
    '[{"label":"Trending products","path":"/trending"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://tingily.com/',
    'https://engine1.tingily.com',
    'INR', 500.00, 100.00, 60
),
(
    'meesho',
    'Meesho Supplier OMS',
    'Meesho',
    'Marketplace',
    'Order sync, stock push, and browser-worker panel automation.',
    '[{"label":"Order Manager (OMS)","path":"/orders"},{"label":"Marketplaces","path":"/marketplaces"},{"label":"Inventory stock push","path":"/inventory"}]'::jsonb,
    '["platform-api","meesho-browser-worker"]'::jsonb,
    'https://supplier.meesho.com/',
    'https://supplier.meesho.com/',
    'INR', NULL, NULL, 70
),
(
    'shiprocket',
    'Shiprocket',
    'Shiprocket',
    'Logistics',
    'Non-marketplace courier AWB / labels from OMS.',
    '[{"label":"Order Manager · Courier","path":"/orders"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://app.shiprocket.in/',
    'https://apidocs.shiprocket.in/',
    'INR', 1000.00, 200.00, 80
),
(
    'gstinapi',
    'GSTinAPI',
    'gstinapi.in',
    'Compliance',
    'GSTIN verification for wholesale / Live Stock suppliers.',
    '[{"label":"Live Stock","path":"/live-stock"},{"label":"Wholesale supplier store","path":"/supplier/store"}]'::jsonb,
    '["platform-api","supplier-service"]'::jsonb,
    'https://www.gstinapi.in/',
    'https://www.gstinapi.in/',
    'INR', 500.00, 100.00, 90
)
ON CONFLICT (service_key) DO NOTHING;
