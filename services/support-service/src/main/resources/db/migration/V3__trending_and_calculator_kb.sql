-- Add missing product-area articles so chat RAG does not fall through to Product Shoot for "trending products".

INSERT INTO support_knowledge_articles
    (slug, title, summary, body, locale, category, tags, active, verified, sort_order)
SELECT
    'trending-products-guide',
    'Trending products research',
    'Find in-demand Meesho, Flipkart, and Amazon products inside Catalog Studio Trending.',
    $kb$Catalog Studio **Trending** helps sellers research products that are in demand on marketplaces before they create listings.

**Where to open it**
- Dashboard → **Trending**

**What it does**
- Browse trending / researched products for **Meesho**, **Flipkart**, and **Amazon**
- Filter by marketplace and category
- Use results for catalog planning and listing decisions

**What it is NOT**
- Trending is **not** Product Shoot
- Trending does **not** generate AI catalog photos
- Photo / AI image generation belongs under **Shoot**

If Trending results look empty or fail to load, note the marketplace and time, then create a support ticket.$kb$,
    'en', 'PRODUCTS', 'trending,products,meesho,flipkart,amazon,research,bestseller,demand', TRUE, TRUE, 15
WHERE NOT EXISTS (
    SELECT 1 FROM support_knowledge_articles WHERE slug = 'trending-products-guide' AND locale = 'en'
);

INSERT INTO support_knowledge_articles
    (slug, title, summary, body, locale, category, tags, active, verified, sort_order)
SELECT
    'meesho-profit-calculator',
    'Meesho profit calculator',
    'Estimate Meesho selling economics: commission, shipping, returns, and profit.',
    $kb$Catalog Studio includes a **Meesho profit calculator** so sellers can estimate margins before listing.

**Where to open it**
- Dashboard → Tools → **Meesho calculator**
- Public guest page: **/calculator**

**Typical inputs**
- Selling price, product cost, GST, commission, shipping, packing, return rates, ads

This tool is a calculator only — it does not place Meesho orders or change your plan.$kb$,
    'en', 'PRODUCTS', 'calculator,meesho,profit,commission,margin', TRUE, TRUE, 25
WHERE NOT EXISTS (
    SELECT 1 FROM support_knowledge_articles WHERE slug = 'meesho-profit-calculator' AND locale = 'en'
);

-- Reduce false matches: product-shoot should not own generic "products" queries alone.
UPDATE support_knowledge_articles
SET tags = 'shoot,photos,quota,catalog-photos,ai-photos,image-generation'
WHERE slug = 'product-shoot-guide' AND locale = 'en';
