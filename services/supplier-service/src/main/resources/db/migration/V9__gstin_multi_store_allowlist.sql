-- Super-admin allowlist: a saved GSTIN may be used by more than one wholesale store.
-- Default production rule stays 1 GSTIN = 1 store. owner_user_id remains unique
-- so each supplier account still owns at most one store.

CREATE TABLE IF NOT EXISTS wholesale_gstin_multi_store_allows (
    gstin           VARCHAR(15) PRIMARY KEY,
    note            VARCHAR(500),
    created_by      BIGINT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wholesale_gstin_multi_store_allows_gstin CHECK (char_length(gstin) = 15)
);

CREATE TABLE IF NOT EXISTS wholesale_gstin_registry (
    gstin           VARCHAR(15) PRIMARY KEY
);

INSERT INTO wholesale_gstin_registry (gstin)
SELECT DISTINCT gstin
FROM wholesale_stores
WHERE gstin IS NOT NULL AND char_length(gstin) = 15
ON CONFLICT (gstin) DO NOTHING;

DROP INDEX IF EXISTS uq_wholesale_stores_gstin;

CREATE INDEX IF NOT EXISTS idx_wholesale_stores_gstin
    ON wholesale_stores (gstin);
