-- Audience pick modes: All / Ascending (recent) / Descending (oldest) / Mid-from-date.
-- Mid join date is the calendar start point for "mid audience".

ALTER TABLE promo_campaign_requests
    ADD COLUMN IF NOT EXISTS mid_join_date TIMESTAMPTZ;

ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_reg_sort;

ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_reg_sort CHECK (
        registration_sort IS NULL OR registration_sort IN (
            'NEWEST_FIRST',
            'OLDEST_FIRST',
            'ALL',
            'ASCENDING',
            'DESCENDING',
            'MID_FROM_DATE'
        )
    );

-- Map legacy labels if any stray values exist (no-op for valid rows).
UPDATE promo_campaign_requests
SET registration_sort = 'ASCENDING'
WHERE registration_sort = 'NEWEST_FIRST';

UPDATE promo_campaign_requests
SET registration_sort = 'DESCENDING'
WHERE registration_sort = 'OLDEST_FIRST';
