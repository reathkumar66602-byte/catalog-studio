-- Product analysis guide for support chat.
-- Applied after V15 because production already recorded V15 before this article shipped.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'ai-product-analysis-guide',
    'en',
    'Product analysis: AI listing copy from photos',
    'Upload product photos to generate marketplace titles, descriptions, and attributes. Separate from Trending research and label crop.',
    $kb$**Product analysis** turns your product photos into marketplace listing copy for Meesho, Flipkart, or Amazon.

## Where to open
1. Sign in to Catalog Studio.
2. Open **Seller tools → Product analysis** (`/products/analyze`).

## How to use it
1. Upload one or more product photos.
2. Choose the target marketplace.
3. Catalog Studio generates an SEO title, description, attributes, and category suggestions.
4. Review the copy and save it to **Products**, or open **Analysis History**.

Each run uses the monthly photo-analysis quota on the active plan.

## What it is not
- Not **Trending products** research (`/trending`).
- Not **Product Shoot** AI catalog photos (`/shoot`).
- Not shipping-label crop (`/tools/labels`).
- Not the Meesho profit calculator (`/tools/meesho-calculator`).$kb$,
    'product analysis,analysis,analyze,listing generator,seo title,photo analysis,ai analysis',
    'PRODUCTS',
    TRUE,
    TRUE,
    16
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    active = TRUE,
    verified = TRUE,
    sort_order = EXCLUDED.sort_order;
