-- Seller SMS uses approved DLT shells; store shape + short greeting separately from free-form Email/WA copy.
ALTER TABLE promo_campaign_requests
    ADD COLUMN IF NOT EXISTS sms_template_shape VARCHAR(16),
    ADD COLUMN IF NOT EXISTS sms_greeting VARCHAR(30);

COMMENT ON COLUMN promo_campaign_requests.sms_template_shape IS 'CONTENT or LINK — India DLT approved promo shell';
COMMENT ON COLUMN promo_campaign_requests.sms_greeting IS 'Short alphanumeric greeting for CONTENT shell (max 30)';
