-- Enterprise Web Push subscriptions, per-user notification preferences,
-- and idempotent deduplication + fast unread-count indexes on user_notifications.

ALTER TABLE user_notifications
    ADD COLUMN IF NOT EXISTS dedup_key VARCHAR(160);

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_notifications_dedup_key
    ON user_notifications (dedup_key)
    WHERE dedup_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_user_notifications_user_unread
    ON user_notifications (user_id, created_at DESC)
    WHERE read_at IS NULL;

CREATE TABLE IF NOT EXISTS user_push_subscriptions (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    endpoint        TEXT NOT NULL,
    endpoint_hash   VARCHAR(64) NOT NULL UNIQUE,
    p256dh          VARCHAR(255) NOT NULL,
    auth            VARCHAR(255) NOT NULL,
    user_agent      VARCHAR(300),
    device_label    VARCHAR(120),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    fail_count      INT NOT NULL DEFAULT 0,
    last_success_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_push_subs_user_active
    ON user_push_subscriptions (user_id)
    WHERE active = TRUE;

CREATE TABLE IF NOT EXISTS user_notification_preferences (
    user_id                   BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    push_enabled              BOOLEAN NOT NULL DEFAULT TRUE,
    order_received_enabled    BOOLEAN NOT NULL DEFAULT TRUE,
    order_updates_enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    inventory_updates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    promotions_enabled        BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
