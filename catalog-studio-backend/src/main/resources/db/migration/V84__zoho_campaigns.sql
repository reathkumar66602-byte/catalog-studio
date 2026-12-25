-- Zoho Campaigns: public HTML snapshots for content_url import, run tracking, ops monitor.
-- Also allow PAUSED on admin campaign runs (already used by dispatch).

ALTER TABLE campaign_runs DROP CONSTRAINT IF EXISTS chk_campaign_runs_status;
ALTER TABLE campaign_runs
    ADD CONSTRAINT chk_campaign_runs_status
    CHECK (status IN ('PENDING', 'RUNNING', 'PAUSED', 'DONE', 'FAILED'));

ALTER TABLE campaign_runs
    ADD COLUMN IF NOT EXISTS zoho_list_key VARCHAR(80),
    ADD COLUMN IF NOT EXISTS zoho_campaign_key VARCHAR(80);

CREATE TABLE IF NOT EXISTS campaign_content_pages (
    id          BIGSERIAL PRIMARY KEY,
    token       UUID         NOT NULL UNIQUE,
    html        TEXT         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_campaign_content_pages_expires
    ON campaign_content_pages (expires_at);

UPDATE third_party_integration
SET display_name = 'Zoho CPaaS email',
    description = 'Zoho CPaaS (formerly ZeptoMail) transactional email for OTP, receipts, and support.',
    portal_url = 'https://cpaas.zoho.in/',
    docs_url = 'https://www.zoho.com/cpaas/help/',
    updated_at = NOW()
WHERE service_key = 'zeptomail';

INSERT INTO third_party_integration (
    service_key, display_name, vendor, category, description,
    menu_features, microservices, portal_url, docs_url,
    wallet_currency, warning_threshold, critical_threshold, sort_order
) VALUES (
    'zoho_campaigns',
    'Zoho Campaigns',
    'Zoho',
    'Email',
    'Bulk, referral, and promotional email. Required for admin campaigns and promo-campaign email.',
    '[{"label":"Users · Campaigns","path":"/admin/users"},{"label":"Promo campaigns","path":"/promo-campaigns"}]'::jsonb,
    '["platform-api"]'::jsonb,
    'https://campaigns.zoho.in/',
    'https://www.zoho.com/campaigns/help/developers/',
    'INR', 500.00, 100.00, 41
)
ON CONFLICT (service_key) DO NOTHING;
