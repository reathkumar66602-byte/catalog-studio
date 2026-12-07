-- Seller/supplier paid outreach campaigns (approve → pay → lodge). Email MVP.

CREATE TABLE IF NOT EXISTS promo_campaign_rate_cards (
    id                BIGSERIAL PRIMARY KEY,
    uuid              UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    channel           VARCHAR(20) NOT NULL,
    audience_band     VARCHAR(20) NOT NULL,
    recurrence_count  INT NOT NULL,
    interval_class    VARCHAR(32) NOT NULL,
    platform_cost_inr NUMERIC(12, 2) NOT NULL,
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    version_label     VARCHAR(40) NOT NULL DEFAULT 'v1',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_promo_rate_channel CHECK (channel IN ('EMAIL', 'WHATSAPP', 'SMS')),
    CONSTRAINT chk_promo_rate_audience CHECK (audience_band IN ('100', '1000', '10000', '100000', 'MAX')),
    CONSTRAINT chk_promo_rate_recurrence CHECK (recurrence_count >= 1 AND recurrence_count <= 52),
    CONSTRAINT chk_promo_rate_interval CHECK (interval_class IN (
        'SAME_DAY', 'NEXT_DAY', 'PLUS_10_DAYS', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY'
    )),
    CONSTRAINT uq_promo_rate_card UNIQUE (channel, audience_band, recurrence_count, interval_class, version_label)
);

CREATE TABLE IF NOT EXISTS promo_campaign_requests (
    id                   BIGSERIAL PRIMARY KEY,
    uuid                 UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    requester_user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    kind                 VARCHAR(40) NOT NULL,
    description          TEXT NOT NULL,
    channels_csv         VARCHAR(80) NOT NULL,
    audience_band        VARCHAR(20) NOT NULL,
    recurrence_count     INT NOT NULL,
    interval_class       VARCHAR(32) NOT NULL,
    status               VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    platform_cost_inr    NUMERIC(12, 2),
    profit_inr           NUMERIC(12, 2),
    gst_inr              NUMERIC(12, 2),
    payable_inr          NUMERIC(12, 2),
    gst_rate             NUMERIC(6, 2),
    rate_card_version    VARCHAR(40),
    quoted_at            TIMESTAMPTZ,
    reject_reason        TEXT,
    approved_by_user_id  BIGINT REFERENCES users (id) ON DELETE SET NULL,
    approved_at          TIMESTAMPTZ,
    submitted_at         TIMESTAMPTZ,
    paid_at              TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_promo_req_kind CHECK (kind IN ('STORE_FLAT_DISCOUNT', 'NEWLY_LAUNCH_PRODUCT')),
    CONSTRAINT chk_promo_req_audience CHECK (audience_band IN ('100', '1000', '10000', '100000', 'MAX')),
    CONSTRAINT chk_promo_req_recurrence CHECK (recurrence_count >= 1 AND recurrence_count <= 52),
    CONSTRAINT chk_promo_req_interval CHECK (interval_class IN (
        'SAME_DAY', 'NEXT_DAY', 'PLUS_10_DAYS', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY'
    )),
    CONSTRAINT chk_promo_req_status CHECK (status IN (
        'DRAFT', 'PENDING_APPROVAL', 'REJECTED', 'APPROVED_AWAITING_PAYMENT',
        'PAYMENT_EXPIRED', 'PAID', 'SCHEDULED', 'RUNNING', 'COMPLETED', 'CANCELLED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_req_requester
    ON promo_campaign_requests (requester_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_promo_req_status
    ON promo_campaign_requests (status, created_at DESC);

CREATE TABLE IF NOT EXISTS promo_campaign_images (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    request_id      BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    storage_key     VARCHAR(512) NOT NULL,
    content_type    VARCHAR(120),
    original_name   VARCHAR(255),
    sort_order      INT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_promo_images_request
    ON promo_campaign_images (request_id, sort_order);

CREATE TABLE IF NOT EXISTS promo_campaign_payments (
    id                   BIGSERIAL PRIMARY KEY,
    uuid                 UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    request_id           BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    provider             VARCHAR(40) NOT NULL DEFAULT 'CASHFREE',
    order_id             VARCHAR(120) NOT NULL UNIQUE,
    payment_session_id   VARCHAR(255),
    amount_inr           NUMERIC(12, 2) NOT NULL,
    status               VARCHAR(40) NOT NULL DEFAULT 'CREATED',
    expires_at           TIMESTAMPTZ,
    paid_at              TIMESTAMPTZ,
    gateway_payment_id   VARCHAR(120),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_promo_pay_status CHECK (status IN (
        'CREATED', 'SENT', 'PAID', 'EXPIRED', 'FAILED', 'CANCELLED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_pay_request
    ON promo_campaign_payments (request_id, created_at DESC);

CREATE TABLE IF NOT EXISTS promo_campaign_schedules (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    request_id      BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    wave_index      INT NOT NULL,
    run_at          TIMESTAMPTZ NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    sent_count      INT NOT NULL DEFAULT 0,
    failed_count    INT NOT NULL DEFAULT 0,
    last_error      TEXT,
    started_at      TIMESTAMPTZ,
    finished_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_promo_schedule_wave UNIQUE (request_id, wave_index),
    CONSTRAINT chk_promo_schedule_status CHECK (status IN (
        'PENDING', 'RUNNING', 'COMPLETED', 'FAILED', 'CANCELLED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_schedules_due
    ON promo_campaign_schedules (status, run_at);

CREATE TABLE IF NOT EXISTS promo_campaign_status_events (
    id               BIGSERIAL PRIMARY KEY,
    request_id       BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    from_status      VARCHAR(40),
    to_status        VARCHAR(40) NOT NULL,
    actor_user_id    BIGINT REFERENCES users (id) ON DELETE SET NULL,
    note             TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_promo_status_events_request
    ON promo_campaign_status_events (request_id, created_at DESC);

-- Seed v1 rate card (INR platform cost before 20% profit + GST). Email MVP prices; WA/SMS seeded for later.
INSERT INTO promo_campaign_rate_cards
    (channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label)
SELECT *
FROM (VALUES
    ('EMAIL', '100', 1, 'SAME_DAY', 49.00, 'v1'),
    ('EMAIL', '100', 1, 'NEXT_DAY', 49.00, 'v1'),
    ('EMAIL', '100', 1, 'PLUS_10_DAYS', 59.00, 'v1'),
    ('EMAIL', '100', 1, 'MONTHLY', 79.00, 'v1'),
    ('EMAIL', '1000', 1, 'SAME_DAY', 399.00, 'v1'),
    ('EMAIL', '1000', 1, 'NEXT_DAY', 399.00, 'v1'),
    ('EMAIL', '1000', 1, 'MONTHLY', 499.00, 'v1'),
    ('EMAIL', '10000', 1, 'SAME_DAY', 2999.00, 'v1'),
    ('EMAIL', '10000', 1, 'MONTHLY', 3499.00, 'v1'),
    ('EMAIL', '100000', 1, 'SAME_DAY', 19999.00, 'v1'),
    ('EMAIL', 'MAX', 1, 'SAME_DAY', 49999.00, 'v1'),
    ('EMAIL', '100', 2, 'SAME_DAY', 89.00, 'v1'),
    ('EMAIL', '100', 3, 'SAME_DAY', 129.00, 'v1'),
    ('EMAIL', '1000', 2, 'SAME_DAY', 699.00, 'v1'),
    ('EMAIL', '1000', 3, 'SAME_DAY', 999.00, 'v1'),
    ('WHATSAPP', '100', 1, 'SAME_DAY', 199.00, 'v1'),
    ('WHATSAPP', '1000', 1, 'SAME_DAY', 1499.00, 'v1'),
    ('WHATSAPP', '10000', 1, 'SAME_DAY', 9999.00, 'v1'),
    ('SMS', '100', 1, 'SAME_DAY', 149.00, 'v1'),
    ('SMS', '1000', 1, 'SAME_DAY', 999.00, 'v1'),
    ('SMS', '10000', 1, 'SAME_DAY', 6999.00, 'v1')
) AS v(channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label)
ON CONFLICT DO NOTHING;
