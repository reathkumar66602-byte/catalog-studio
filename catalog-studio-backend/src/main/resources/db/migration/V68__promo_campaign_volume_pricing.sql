-- Production promo pricing: CUSTOM is per-recipient (not flat), plus provider cost estimates.
ALTER TABLE promo_campaign_pricing_settings
    ADD COLUMN IF NOT EXISTS email_provider_cost_inr NUMERIC(10, 4) NOT NULL DEFAULT 0.0500,
    ADD COLUMN IF NOT EXISTS whatsapp_provider_cost_inr NUMERIC(10, 4) NOT NULL DEFAULT 0.9500,
    ADD COLUMN IF NOT EXISTS sms_provider_cost_inr NUMERIC(10, 4) NOT NULL DEFAULT 0.2000;

UPDATE promo_campaign_pricing_settings
SET email_provider_cost_inr = COALESCE(email_provider_cost_inr, 0.0500),
    whatsapp_provider_cost_inr = COALESCE(whatsapp_provider_cost_inr, 0.9500),
    sms_provider_cost_inr = COALESCE(sms_provider_cost_inr, 0.2000)
WHERE active = TRUE;

-- CUSTOM rate cards become per-recipient unit prices (covers provider + base margin before % markup).
UPDATE promo_campaign_rate_cards
SET platform_cost_inr = 0.50
WHERE channel = 'EMAIL' AND audience_band = 'CUSTOM' AND active = TRUE;

UPDATE promo_campaign_rate_cards
SET platform_cost_inr = 2.00
WHERE channel = 'WHATSAPP' AND audience_band = 'CUSTOM' AND active = TRUE;

UPDATE promo_campaign_rate_cards
SET platform_cost_inr = 1.50
WHERE channel = 'SMS' AND audience_band = 'CUSTOM' AND active = TRUE;

-- Ensure CUSTOM rows exist if seed only had 100/1000 bands earlier.
INSERT INTO promo_campaign_rate_cards
    (channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label, active)
SELECT v.channel, v.audience_band, v.recurrence_count, v.interval_class, v.platform_cost_inr, v.version_label, TRUE
FROM (VALUES
    ('EMAIL', 'CUSTOM', 1, 'SAME_DAY', 0.50, 'v1'),
    ('WHATSAPP', 'CUSTOM', 1, 'SAME_DAY', 2.00, 'v1'),
    ('SMS', 'CUSTOM', 1, 'SAME_DAY', 1.50, 'v1'),
    ('EMAIL', '500', 1, 'SAME_DAY', 199.00, 'v1'),
    ('WHATSAPP', '500', 1, 'SAME_DAY', 799.00, 'v1'),
    ('SMS', '500', 1, 'SAME_DAY', 499.00, 'v1')
) AS v(channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label)
WHERE NOT EXISTS (
    SELECT 1 FROM promo_campaign_rate_cards r
    WHERE r.channel = v.channel
      AND r.audience_band = v.audience_band
      AND r.recurrence_count = v.recurrence_count
      AND r.interval_class = v.interval_class
      AND r.version_label = v.version_label
      AND r.active = TRUE
);
