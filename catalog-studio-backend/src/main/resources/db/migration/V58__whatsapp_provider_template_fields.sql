-- Dynamic Meta/MSG91 template binding on campaign notification templates.
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS provider_template_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS template_language VARCHAR(16) DEFAULT 'en';

COMMENT ON COLUMN notification_templates.provider_template_name IS
    'Provider template id/name (Meta Cloud API template name, or MSG91 flow/template_id when used for SMS).';
COMMENT ON COLUMN notification_templates.template_language IS
    'Meta template language code (e.g. en, en_US). Ignored for non-Meta channels.';

-- Bind existing WhatsApp campaign templates to the shared Meta marketing template.
UPDATE notification_templates
SET provider_template_name = 'catalog_studio_promo',
    template_language = 'en'
WHERE channel = 'WHATSAPP'
  AND (provider_template_name IS NULL OR provider_template_name = '');
