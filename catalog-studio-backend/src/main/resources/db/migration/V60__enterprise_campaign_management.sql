-- Enterprise Campaign & Advertisement Management extensions.
-- Reuses promo_campaign_* (seller-funded) — does not duplicate admin lifecycle campaigns.

-- ---------------------------------------------------------------------------
-- Configurable pricing (profit / platform fee / GST / currency / minimums)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS promo_campaign_pricing_settings (
    id                      BIGSERIAL PRIMARY KEY,
    profit_percent          NUMERIC(8, 2) NOT NULL DEFAULT 10.00,
    platform_fee_percent    NUMERIC(8, 2) NOT NULL DEFAULT 1.00,
    gst_percent             NUMERIC(8, 2),
    minimum_charge_inr      NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    currency                VARCHAR(8) NOT NULL DEFAULT 'INR',
    active                  BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by_user_id      BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO promo_campaign_pricing_settings
    (profit_percent, platform_fee_percent, gst_percent, minimum_charge_inr, currency, active)
SELECT 10.00, 1.00, NULL, 0.00, 'INR', TRUE
WHERE NOT EXISTS (SELECT 1 FROM promo_campaign_pricing_settings WHERE active = TRUE);

-- ---------------------------------------------------------------------------
-- Interest taxonomy (admin-configurable)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS interest_categories (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    parent_id       BIGINT REFERENCES interest_categories (id) ON DELETE CASCADE,
    code            VARCHAR(80) NOT NULL,
    name            VARCHAR(160) NOT NULL,
    sort_order      INT NOT NULL DEFAULT 0,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_interest_category_code UNIQUE (code)
);

CREATE INDEX IF NOT EXISTS idx_interest_categories_parent
    ON interest_categories (parent_id, sort_order);

CREATE TABLE IF NOT EXISTS user_interests (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    interest_id         BIGINT NOT NULL REFERENCES interest_categories (id) ON DELETE CASCADE,
    source              VARCHAR(40) NOT NULL DEFAULT 'PROFILE',
    score               NUMERIC(6, 2) NOT NULL DEFAULT 1.00,
    first_observed_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_observed_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_interest UNIQUE (user_id, interest_id, source),
    CONSTRAINT chk_user_interest_source CHECK (source IN (
        'REGISTRATION', 'PROFILE', 'PURCHASE', 'WISHLIST', 'BROWSE', 'SEARCH', 'ADMIN'
    ))
);

CREATE INDEX IF NOT EXISTS idx_user_interests_interest
    ON user_interests (interest_id);
CREATE INDEX IF NOT EXISTS idx_user_interests_user
    ON user_interests (user_id);

CREATE TABLE IF NOT EXISTS user_interest_history (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    interest_id     BIGINT NOT NULL REFERENCES interest_categories (id) ON DELETE CASCADE,
    action          VARCHAR(20) NOT NULL,
    source          VARCHAR(40) NOT NULL,
    actor_user_id   BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_user_interest_hist_action CHECK (action IN ('ADDED', 'REMOVED', 'UPDATED'))
);

-- ---------------------------------------------------------------------------
-- Marketing consent (channel-specific)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS marketing_consents (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    channel         VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'OPTED_IN',
    source          VARCHAR(40) NOT NULL DEFAULT 'SYSTEM_DEFAULT',
    legal_version   VARCHAR(40),
    granted_at      TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_marketing_consent UNIQUE (user_id, channel),
    CONSTRAINT chk_marketing_consent_channel CHECK (channel IN ('EMAIL', 'WHATSAPP', 'SMS')),
    CONSTRAINT chk_marketing_consent_status CHECK (status IN ('OPTED_IN', 'OPTED_OUT', 'UNKNOWN'))
);

CREATE INDEX IF NOT EXISTS idx_marketing_consents_channel_status
    ON marketing_consents (channel, status);

-- ---------------------------------------------------------------------------
-- Expand audience bands + kinds + request statuses
-- ---------------------------------------------------------------------------
ALTER TABLE promo_campaign_rate_cards
    DROP CONSTRAINT IF EXISTS chk_promo_rate_audience;
ALTER TABLE promo_campaign_rate_cards
    ADD CONSTRAINT chk_promo_rate_audience CHECK (audience_band IN (
        '500', '100', '1000', '10000', '100000', '1000000', 'CUSTOM', 'MAX'
    ));

ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_audience;
ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_audience CHECK (audience_band IN (
        '500', '100', '1000', '10000', '100000', '1000000', 'CUSTOM', 'MAX'
    ));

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
        'CUSTOM_PROMO',
        'SPECIAL_OFFER',
        'PRODUCT_PROMOTION',
        'STORE_PROMOTION',
        'GENERAL_ANNOUNCEMENT',
        'FESTIVAL_SEASONAL'
    ));

ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_status;
ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_status CHECK (status IN (
        'DRAFT', 'PENDING_APPROVAL', 'CHANGES_REQUESTED', 'REJECTED',
        'APPROVED_AWAITING_PAYMENT', 'PAYMENT_EXPIRED', 'PAID',
        'SCHEDULED', 'RUNNING', 'PAUSED', 'COMPLETED', 'FAILED', 'CANCELLED'
    ));

-- Campaign content / targeting columns
ALTER TABLE promo_campaign_requests
    ADD COLUMN IF NOT EXISTS name VARCHAR(200),
    ADD COLUMN IF NOT EXISTS objective VARCHAR(120),
    ADD COLUMN IF NOT EXISTS promotional_title VARCHAR(240),
    ADD COLUMN IF NOT EXISTS short_description VARCHAR(500),
    ADD COLUMN IF NOT EXISTS landing_page_url VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS cta_text VARCHAR(120),
    ADD COLUMN IF NOT EXISTS timezone VARCHAR(64) DEFAULT 'Asia/Kolkata',
    ADD COLUMN IF NOT EXISTS start_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS end_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS priority INT DEFAULT 0,
    ADD COLUMN IF NOT EXISTS coupon_code VARCHAR(80),
    ADD COLUMN IF NOT EXISTS discount_details TEXT,
    ADD COLUMN IF NOT EXISTS recipient_limit INT,
    ADD COLUMN IF NOT EXISTS registration_sort VARCHAR(32) DEFAULT 'NEWEST_FIRST',
    ADD COLUMN IF NOT EXISTS registered_from TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS registered_to TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS interest_match_mode VARCHAR(8) DEFAULT 'OR',
    ADD COLUMN IF NOT EXISTS account_types_csv VARCHAR(200),
    ADD COLUMN IF NOT EXISTS states_csv VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS cities_csv VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS countries_csv VARCHAR(400),
    ADD COLUMN IF NOT EXISTS interest_ids_csv VARCHAR(2000),
    ADD COLUMN IF NOT EXISTS platform_fee_inr NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS review_comment TEXT,
    ADD COLUMN IF NOT EXISTS estimated_audience INT,
    ADD COLUMN IF NOT EXISTS audience_confirmed_at TIMESTAMPTZ;

ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_reg_sort;
ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_reg_sort CHECK (
        registration_sort IS NULL OR registration_sort IN ('NEWEST_FIRST', 'OLDEST_FIRST')
    );
ALTER TABLE promo_campaign_requests
    DROP CONSTRAINT IF EXISTS chk_promo_req_interest_mode;
ALTER TABLE promo_campaign_requests
    ADD CONSTRAINT chk_promo_req_interest_mode CHECK (
        interest_match_mode IS NULL OR interest_match_mode IN ('OR', 'AND')
    );

-- ---------------------------------------------------------------------------
-- Audience snapshot + per-channel delivery (batched, never load all in memory)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS promo_campaign_recipients (
    id                  BIGSERIAL PRIMARY KEY,
    uuid                UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    request_id          BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    schedule_id         BIGINT NOT NULL REFERENCES promo_campaign_schedules (id) ON DELETE CASCADE,
    user_id             BIGINT REFERENCES users (id) ON DELETE SET NULL,
    email_snapshot      VARCHAR(320),
    mobile_snapshot     VARCHAR(32),
    selection_reason    VARCHAR(255),
    status              VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    claimed_at          TIMESTAMPTZ,
    claimed_by          VARCHAR(80),
    processed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_promo_recipient_wave_user UNIQUE (schedule_id, user_id),
    CONSTRAINT chk_promo_recipient_status CHECK (status IN (
        'PENDING', 'CLAIMED', 'SENT', 'PARTIAL', 'FAILED', 'SKIPPED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_recipients_claim
    ON promo_campaign_recipients (schedule_id, status, id);
CREATE INDEX IF NOT EXISTS idx_promo_recipients_request
    ON promo_campaign_recipients (request_id);

CREATE TABLE IF NOT EXISTS promo_campaign_delivery_logs (
    id                  BIGSERIAL PRIMARY KEY,
    uuid                UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    recipient_id        BIGINT NOT NULL REFERENCES promo_campaign_recipients (id) ON DELETE CASCADE,
    channel             VARCHAR(20) NOT NULL,
    status              VARCHAR(24) NOT NULL,
    provider            VARCHAR(40),
    provider_message_id VARCHAR(120),
    error_message       TEXT,
    attempt_count       INT NOT NULL DEFAULT 1,
    idempotency_key     VARCHAR(120) NOT NULL,
    sent_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_promo_delivery_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_promo_delivery_channel CHECK (channel IN ('EMAIL', 'WHATSAPP', 'SMS')),
    CONSTRAINT chk_promo_delivery_status CHECK (status IN (
        'SUBMITTED', 'ACCEPTED', 'DELIVERED', 'FAILED', 'SKIPPED', 'BOUNCED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_delivery_recipient
    ON promo_campaign_delivery_logs (recipient_id, channel);

-- Reviews / changes-requested audit
CREATE TABLE IF NOT EXISTS promo_campaign_reviews (
    id                  BIGSERIAL PRIMARY KEY,
    request_id          BIGINT NOT NULL REFERENCES promo_campaign_requests (id) ON DELETE CASCADE,
    action              VARCHAR(40) NOT NULL,
    comment             TEXT,
    actor_user_id       BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_promo_review_action CHECK (action IN (
        'REQUEST_CHANGES', 'APPROVE', 'REJECT', 'RESUBMIT', 'PAUSE', 'RESUME'
    ))
);

CREATE INDEX IF NOT EXISTS idx_promo_reviews_request
    ON promo_campaign_reviews (request_id, created_at DESC);

-- Lightweight in-app notifications for campaign lifecycle
CREATE TABLE IF NOT EXISTS user_notifications (
    id              BIGSERIAL PRIMARY KEY,
    uuid            UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category        VARCHAR(40) NOT NULL DEFAULT 'CAMPAIGN',
    title           VARCHAR(200) NOT NULL,
    body            TEXT,
    deep_link       VARCHAR(500),
    payload_json    TEXT,
    read_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_notifications_inbox
    ON user_notifications (user_id, created_at DESC);

-- Seed rate cards for new audience bands (inherit from nearest existing)
INSERT INTO promo_campaign_rate_cards
    (channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label)
SELECT *
FROM (VALUES
    ('EMAIL', '500', 1, 'SAME_DAY', 199.00, 'v1'),
    ('EMAIL', '1000000', 1, 'SAME_DAY', 149999.00, 'v1'),
    ('WHATSAPP', '500', 1, 'SAME_DAY', 799.00, 'v1'),
    ('WHATSAPP', '100', 1, 'SAME_DAY', 199.00, 'v1'),
    ('WHATSAPP', '1000', 1, 'SAME_DAY', 1499.00, 'v1'),
    ('WHATSAPP', '10000', 1, 'SAME_DAY', 9999.00, 'v1'),
    ('WHATSAPP', '100000', 1, 'SAME_DAY', 79999.00, 'v1'),
    ('WHATSAPP', '1000000', 1, 'SAME_DAY', 499999.00, 'v1'),
    ('SMS', '500', 1, 'SAME_DAY', 499.00, 'v1'),
    ('SMS', '100', 1, 'SAME_DAY', 149.00, 'v1'),
    ('SMS', '1000', 1, 'SAME_DAY', 999.00, 'v1'),
    ('SMS', '10000', 1, 'SAME_DAY', 6999.00, 'v1'),
    ('SMS', '100000', 1, 'SAME_DAY', 49999.00, 'v1'),
    ('SMS', '1000000', 1, 'SAME_DAY', 349999.00, 'v1'),
    ('EMAIL', 'CUSTOM', 1, 'SAME_DAY', 49.00, 'v1'),
    ('WHATSAPP', 'CUSTOM', 1, 'SAME_DAY', 199.00, 'v1'),
    ('SMS', 'CUSTOM', 1, 'SAME_DAY', 149.00, 'v1')
) AS v(channel, audience_band, recurrence_count, interval_class, platform_cost_inr, version_label)
ON CONFLICT DO NOTHING;

-- Seed interest categories (top-level + key subcategories)
WITH parents AS (
    INSERT INTO interest_categories (code, name, sort_order, active)
    VALUES
        ('electronics', 'Electronics and Technology', 10, TRUE),
        ('mens_fashion', 'Men''s Fashion', 20, TRUE),
        ('womens_fashion', 'Women''s Fashion', 30, TRUE),
        ('fashion_accessories', 'Fashion Accessories', 40, TRUE),
        ('home_kitchen', 'Home and Kitchen', 50, TRUE),
        ('beauty', 'Beauty and Personal Care', 60, TRUE),
        ('footwear', 'Footwear', 70, TRUE),
        ('sports', 'Sports and Fitness', 80, TRUE),
        ('baby_kids', 'Baby and Kids', 90, TRUE),
        ('jewellery_watches', 'Jewellery and Watches', 100, TRUE),
        ('automotive', 'Automotive', 110, TRUE),
        ('books_stationery', 'Books and Stationery', 120, TRUE),
        ('grocery', 'Grocery and Daily Needs', 130, TRUE),
        ('other', 'Other Categories', 140, TRUE)
    ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name
    RETURNING id, code
)
INSERT INTO interest_categories (parent_id, code, name, sort_order, active)
SELECT p.id, v.code, v.name, v.sort_order, TRUE
FROM parents p
JOIN (VALUES
    ('electronics', 'electronics_mobile', 'Mobile Phones', 1),
    ('electronics', 'electronics_laptops', 'Laptops and Computers', 2),
    ('electronics', 'electronics_tablets', 'Tablets', 3),
    ('electronics', 'electronics_watches', 'Smart Watches', 4),
    ('electronics', 'electronics_audio', 'Headphones and Speakers', 5),
    ('electronics', 'electronics_cameras', 'Cameras', 6),
    ('electronics', 'electronics_gaming', 'Gaming Accessories', 7),
    ('electronics', 'electronics_pc_acc', 'Computer Accessories', 8),
    ('electronics', 'electronics_gadgets', 'Electronic Gadgets', 9),
    ('mens_fashion', 'mens_clothing', 'Men''s Clothing', 1),
    ('mens_fashion', 'mens_shirts', 'Shirts', 2),
    ('mens_fashion', 'mens_tshirts', 'T-Shirts', 3),
    ('mens_fashion', 'mens_jeans', 'Jeans and Trousers', 4),
    ('mens_fashion', 'mens_jackets', 'Jackets', 5),
    ('mens_fashion', 'mens_traditional', 'Traditional Wear', 6),
    ('mens_fashion', 'mens_footwear', 'Men''s Footwear', 7),
    ('mens_fashion', 'mens_accessories', 'Men''s Accessories', 8),
    ('womens_fashion', 'womens_clothing', 'Women''s Clothing', 1),
    ('womens_fashion', 'womens_dresses', 'Dresses', 2),
    ('womens_fashion', 'womens_sarees', 'Sarees', 3),
    ('womens_fashion', 'womens_kurtis', 'Kurtis', 4),
    ('womens_fashion', 'womens_western', 'Western Wear', 5),
    ('womens_fashion', 'womens_ethnic', 'Ethnic Wear', 6),
    ('womens_fashion', 'womens_footwear', 'Women''s Footwear', 7),
    ('womens_fashion', 'womens_handbags', 'Handbags', 8),
    ('womens_fashion', 'womens_accessories', 'Women''s Accessories', 9),
    ('fashion_accessories', 'acc_watches', 'Watches', 1),
    ('fashion_accessories', 'acc_sunglasses', 'Sunglasses', 2),
    ('fashion_accessories', 'acc_belts', 'Belts', 3),
    ('fashion_accessories', 'acc_wallets', 'Wallets', 4),
    ('fashion_accessories', 'acc_bags', 'Bags', 5),
    ('fashion_accessories', 'acc_jewellery', 'Jewellery', 6),
    ('home_kitchen', 'home_appliances', 'Home Appliances', 1),
    ('home_kitchen', 'kitchen_appliances', 'Kitchen Appliances', 2),
    ('home_kitchen', 'furniture', 'Furniture', 3),
    ('home_kitchen', 'home_decor', 'Home Decor', 4),
    ('home_kitchen', 'kitchenware', 'Kitchenware', 5),
    ('beauty', 'cosmetics', 'Cosmetics', 1),
    ('beauty', 'skincare', 'Skincare', 2),
    ('beauty', 'haircare', 'Haircare', 3),
    ('beauty', 'perfumes', 'Perfumes', 4),
    ('footwear', 'shoes_men', 'Men''s Shoes', 1),
    ('footwear', 'shoes_women', 'Women''s Shoes', 2),
    ('footwear', 'shoes_sports', 'Sports Shoes', 3),
    ('sports', 'fitness_equipment', 'Fitness Equipment', 1),
    ('sports', 'sportswear', 'Sportswear', 2),
    ('baby_kids', 'baby_clothing', 'Baby Clothing', 1),
    ('baby_kids', 'kids_clothing', 'Kids'' Clothing', 2),
    ('baby_kids', 'toys', 'Toys', 3),
    ('jewellery_watches', 'gold_jewellery', 'Gold Jewellery', 1),
    ('jewellery_watches', 'silver_jewellery', 'Silver Jewellery', 2),
    ('automotive', 'car_accessories', 'Car Accessories', 1),
    ('automotive', 'bike_accessories', 'Bike Accessories', 2),
    ('books_stationery', 'books', 'Books', 1),
    ('books_stationery', 'office_supplies', 'Office Supplies', 2),
    ('grocery', 'grocery_food', 'Grocery', 1),
    ('grocery', 'household', 'Household Essentials', 2),
    ('other', 'other_custom', 'Other / Custom', 1)
) AS v(parent_code, code, name, sort_order) ON p.code = v.parent_code
ON CONFLICT (code) DO NOTHING;
