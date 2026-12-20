-- Store soft-delete lifecycle + store staff memberships (seats under owner).

ALTER TABLE wholesale_stores
    ADD COLUMN IF NOT EXISTS deletion_requested_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS deletion_visible_until TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS purge_after TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS deletion_revoked_at TIMESTAMPTZ;

ALTER TABLE wholesale_stores DROP CONSTRAINT IF EXISTS chk_wholesale_stores_status;
ALTER TABLE wholesale_stores
    ADD CONSTRAINT chk_wholesale_stores_status
    CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'CLOSING', 'PENDING_PURGE'));

CREATE INDEX IF NOT EXISTS idx_wholesale_stores_purge
    ON wholesale_stores (status, deletion_visible_until, purge_after);

CREATE TABLE IF NOT EXISTS wholesale_store_members (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    store_id        BIGINT NOT NULL REFERENCES wholesale_stores (id) ON DELETE CASCADE,
    user_id         BIGINT NOT NULL,
    role            VARCHAR(32) NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'INVITED',
    invited_by      BIGINT,
    invited_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    activated_at    TIMESTAMPTZ,
    disabled_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_wholesale_store_members_store_user UNIQUE (store_id, user_id),
    CONSTRAINT chk_wholesale_store_members_role CHECK (role IN ('OWNER', 'MANAGER', 'BILLING', 'INVENTORY')),
    CONSTRAINT chk_wholesale_store_members_status CHECK (status IN ('INVITED', 'ACTIVE', 'DISABLED'))
);

CREATE INDEX IF NOT EXISTS idx_wholesale_store_members_user
    ON wholesale_store_members (user_id, status);

CREATE INDEX IF NOT EXISTS idx_wholesale_store_members_store
    ON wholesale_store_members (store_id, status);

-- Bootstrap OWNER membership for existing stores.
INSERT INTO wholesale_store_members (store_id, user_id, role, status, invited_by, invited_at, activated_at)
SELECT s.id, s.owner_user_id, 'OWNER', 'ACTIVE', s.owner_user_id, s.created_at, s.created_at
FROM wholesale_stores s
WHERE NOT EXISTS (
    SELECT 1 FROM wholesale_store_members m
    WHERE m.store_id = s.id AND m.user_id = s.owner_user_id
);
