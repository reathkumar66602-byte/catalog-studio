-- Enterprise owner-vault controls:
-- recovery codes, audit log, time-limited support grants, shared unlock metadata,
-- and khata amount sealing with the same owner DEK.

ALTER TABLE store_vault_keys
    ADD COLUMN IF NOT EXISTS rotation_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS rotation_reason VARCHAR(80);

CREATE TABLE IF NOT EXISTS store_vault_recovery_codes (
    id              BIGSERIAL PRIMARY KEY,
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    code_hash       VARCHAR(64) NOT NULL UNIQUE,
    kdf_salt        TEXT NOT NULL,
    kdf_iterations  INT NOT NULL DEFAULT 210000,
    wrapped_dek     TEXT NOT NULL,
    used_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_store_vault_recovery_store
    ON store_vault_recovery_codes (store_id)
    WHERE used_at IS NULL;

CREATE TABLE IF NOT EXISTS store_vault_audit (
    id              BIGSERIAL PRIMARY KEY,
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    actor_user_id   BIGINT,
    actor_role      VARCHAR(32),
    action          VARCHAR(40) NOT NULL,
    detail          VARCHAR(240),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_store_vault_audit_store_created
    ON store_vault_audit (store_id, created_at DESC);

CREATE TABLE IF NOT EXISTS store_vault_break_glass (
    id              BIGSERIAL PRIMARY KEY,
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    grant_hash      VARCHAR(64) NOT NULL UNIQUE,
    kdf_salt        TEXT NOT NULL,
    kdf_iterations  INT NOT NULL DEFAULT 210000,
    wrapped_dek     TEXT NOT NULL,
    issued_by       BIGINT NOT NULL,
    ticket_ref      VARCHAR(80),
    expires_at      TIMESTAMPTZ NOT NULL,
    redeemed_by     BIGINT,
    redeemed_at     TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_store_vault_break_glass_store
    ON store_vault_break_glass (store_id, expires_at DESC);

ALTER TABLE wholesale_parties
    ADD COLUMN IF NOT EXISTS party_amounts_enc TEXT;

ALTER TABLE wholesale_parties
    ALTER COLUMN opening_balance DROP NOT NULL,
    ALTER COLUMN current_balance DROP NOT NULL;

ALTER TABLE wholesale_party_entries
    ADD COLUMN IF NOT EXISTS entry_amounts_enc TEXT;

ALTER TABLE wholesale_party_entries
    ALTER COLUMN amount DROP NOT NULL,
    ALTER COLUMN balance_after DROP NOT NULL;

CREATE INDEX IF NOT EXISTS idx_wholesale_parties_store_enc
    ON wholesale_parties (store_id)
    WHERE party_amounts_enc IS NOT NULL;

CREATE TABLE IF NOT EXISTS wholesale_party_pending_posts (
    id              BIGSERIAL PRIMARY KEY,
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    party_uuid      UUID NOT NULL,
    amount          NUMERIC(14, 2) NOT NULL,
    reference_id    VARCHAR(80),
    note            VARCHAR(500),
    actor_user_id   BIGINT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    applied_at      TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_party_pending_store_open
    ON wholesale_party_pending_posts (store_id)
    WHERE applied_at IS NULL;
