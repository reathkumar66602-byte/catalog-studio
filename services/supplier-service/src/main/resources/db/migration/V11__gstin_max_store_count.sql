-- Super Admin sets how many wholesale stores may share one GSTIN.
-- Unlisted GSTINs stay at the default of 1 store. Existing allowlist rows
-- previously meant unlimited extra stores; backfill a safe cap from live usage.

ALTER TABLE wholesale_gstin_multi_store_allows
    ADD COLUMN IF NOT EXISTS max_store_count INT;

ALTER TABLE wholesale_gstin_multi_store_allows
    ADD COLUMN IF NOT EXISTS updated_by BIGINT;

ALTER TABLE wholesale_gstin_multi_store_allows
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;

UPDATE wholesale_gstin_multi_store_allows a
SET max_store_count = GREATEST(
        2,
        COALESCE((SELECT COUNT(*) FROM wholesale_stores s WHERE UPPER(s.gstin) = a.gstin), 0)
    ),
    updated_at = COALESCE(a.updated_at, a.created_at)
WHERE a.max_store_count IS NULL;

ALTER TABLE wholesale_gstin_multi_store_allows
    ALTER COLUMN max_store_count SET DEFAULT 2;

ALTER TABLE wholesale_gstin_multi_store_allows
    ALTER COLUMN max_store_count SET NOT NULL;

ALTER TABLE wholesale_gstin_multi_store_allows
    DROP CONSTRAINT IF EXISTS chk_wholesale_gstin_multi_store_allows_max;
ALTER TABLE wholesale_gstin_multi_store_allows
    ADD CONSTRAINT chk_wholesale_gstin_multi_store_allows_max
    CHECK (max_store_count BETWEEN 2 AND 50);
