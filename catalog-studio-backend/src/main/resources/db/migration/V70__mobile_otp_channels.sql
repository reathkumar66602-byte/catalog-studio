-- Mobile OTP via SMS / WhatsApp (register, settings update, checkout verify).
-- SMS/WA delivery stays gated on approved DLT / Meta OTP templates in env.

ALTER TABLE otp_challenges
    ADD COLUMN IF NOT EXISTS mobile VARCHAR(20),
    ADD COLUMN IF NOT EXISTS channel VARCHAR(16) NOT NULL DEFAULT 'EMAIL';

ALTER TABLE otp_challenges DROP CONSTRAINT IF EXISTS chk_otp_purpose;
ALTER TABLE otp_challenges
    ADD CONSTRAINT chk_otp_purpose CHECK (purpose IN (
        'REGISTER', 'LOGIN', 'VERIFY_EMAIL', 'VERIFY_MOBILE', 'UPDATE_MOBILE'
    ));

ALTER TABLE otp_challenges DROP CONSTRAINT IF EXISTS chk_otp_channel;
ALTER TABLE otp_challenges
    ADD CONSTRAINT chk_otp_channel CHECK (channel IN ('EMAIL', 'SMS', 'WHATSAPP'));

CREATE INDEX IF NOT EXISTS idx_otp_challenges_mobile ON otp_challenges (mobile)
    WHERE mobile IS NOT NULL;
