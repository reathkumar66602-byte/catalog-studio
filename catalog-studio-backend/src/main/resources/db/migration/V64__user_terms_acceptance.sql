-- Persist Terms / Privacy acceptance for audit evidence (DPDP / e-commerce rules).
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS terms_accepted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS terms_version VARCHAR(40);

COMMENT ON COLUMN users.terms_accepted_at IS 'When the user accepted Terms of Service / Privacy Policy';
COMMENT ON COLUMN users.terms_version IS 'Legal document version string accepted at registration';
