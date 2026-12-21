-- Keep Meesho browser worker health visible, but stop Email/WhatsApp DOWN and recovery alerts.
-- The worker runs through a laptop home-exit tunnel and flaps independently of the core stack.

ALTER TABLE monitoring_alert_config
    ADD COLUMN IF NOT EXISTS muted_services TEXT NOT NULL DEFAULT '';

UPDATE monitoring_alert_config
SET muted_services = CASE
        WHEN muted_services IS NULL OR btrim(muted_services) = '' THEN 'meesho-browser-worker'
        WHEN muted_services ILIKE '%meesho-browser-worker%' THEN muted_services
        ELSE muted_services || ',meesho-browser-worker'
    END,
    updated_at = NOW()
WHERE id = 1;
