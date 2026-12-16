-- Promo audience: explicit recipient picks + indexes for million-user scale.

ALTER TABLE promo_campaign_requests
    ADD COLUMN IF NOT EXISTS audience_mode VARCHAR(16) NOT NULL DEFAULT 'FILTER';

ALTER TABLE promo_campaign_requests
    ADD COLUMN IF NOT EXISTS target_user_ids JSONB NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_audience_mode;

ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_audience_mode CHECK (
        audience_mode IN ('FILTER', 'SELECTED')
    );

-- History / list: requester timeline without scanning all rows.
CREATE INDEX IF NOT EXISTS idx_promo_req_requester_created
    ON promo_campaign_requests (requester_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_promo_req_requester_status_created
    ON promo_campaign_requests (requester_user_id, status, created_at DESC);

-- Audience filter hot path: ACTIVE workspace users by join date.
CREATE INDEX IF NOT EXISTS idx_users_status_role_created
    ON users (status, role, created_at DESC);

-- Prefix search for pick-people (email / name); mobile already indexed.
CREATE INDEX IF NOT EXISTS idx_users_email_lower
    ON users (lower(email));

CREATE INDEX IF NOT EXISTS idx_users_name_lower
    ON users (lower(name));
