-- Expand seller promo kinds beyond flat discount / product launch.
ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_kind;

ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_kind CHECK (kind IN (
        'STORE_FLAT_DISCOUNT',
        'NEWLY_LAUNCH_PRODUCT',
        'SUPPLIER_PRODUCT',
        'NEW_SUPPLIER',
        'NEW_COMPANY',
        'CATEGORY_ELECTRONICS',
        'CATEGORY_GENERAL',
        'SEASONAL_OFFER',
        'CUSTOM_PROMO'
    ));
