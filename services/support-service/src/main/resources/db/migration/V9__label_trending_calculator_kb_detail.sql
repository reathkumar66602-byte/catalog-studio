-- Detailed KB for Label crop, Trending products, and Meesho profit calculator
-- so Support AI Chat can answer seller questions with accurate steps.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'shipping-label-crop-guide',
    'en',
    'Shipping label crop: Flipkart, Meesho, Amazon, and Merge PDF',
    'How to crop marketplace shipping-label PDFs for thermal or A4 printers, merge PDFs, limits, and troubleshooting.',
    $kb$Catalog Studio **Label tools** crop marketplace **shipping-label PDFs** (Flipkart, Meesho, Amazon) so invoices are removed and labels print cleanly on a thermal label printer or A4. Processing stays **in your browser** — Catalog Studio does not upload your label PDF to our servers for crop/merge.

## Where to open
1. Sign in to Catalog Studio.
2. Open **Seller tools → Label tools** (`/tools/labels`).
3. Choose a tool card:
   - **Flipkart Label Crop** → `/tools/labels/flipkart`
   - **Meesho Label Crop** → `/tools/labels/meesho`
   - **Amazon Label Crop** → `/tools/labels/amazon`
   - **Merge PDF** → `/tools/labels/merge`
4. Public marketing URLs (`/shipping-label-crop`, `/meesho-shipping-label-crop`, `/amazon-shipping-label-crop`, `/merge-pdf`) send guests to login, then to the matching tool.

## How to crop a shipping label (Flipkart / Meesho / Amazon)
1. Open the marketplace crop page.
2. Upload **one PDF** only (shipping labels from that marketplace seller panel).
3. Choose printer mode:
   - **Label Printer** — one label per **4×6** thermal page.
   - **A4 Printer** — up to **4 labels per A4 sheet** (2×2).
4. Optional: paste a store **review / feedback http(s) URL** to append thank-you + QR pages after each label. Leave blank for crop-only.
5. Wait for processing, then click **Prepare Shipping Labels**.
6. Download `catalogStudioCrop-{timestamp}.pdf` from the browser downloads.

**Defaults:** Flipkart defaults to **A4**; Meesho and Amazon default to **Label Printer**. Meesho/Amazon A4 cells may rotate 90° when laying out.

## Merge PDF
1. Open **Merge PDF**.
2. Select **2 to 40** PDF files (each ≤ **25 MB**).
3. Files merge **in the order you selected** (pages concatenated; no re-crop).
4. Click **Merge PDFs** and download `catalogStudioMerge-{timestamp}.pdf`.
Tip: crop first, then merge if you need one print file.

## Limits
- Crop input: PDF only, max **40 MB** per file.
- Merge: **2–40** files, **25 MB** each.
- Active plan required; if the account **requires recharge**, label tools redirect to **Subscription**.

## What Label tools are NOT
- Not for product catalog photo sizing (that is listing images / Shoot).
- Not the **Chrome extension** (extension autofills Meesho listing fields: GST, HSN, packer — open **Seller tools → Extension**).
- Not courier label generation from OMS (Shiprocket/Delhivery when configured is under Orders/OMS).

## Troubleshooting
- “Choose a PDF file” → wrong file type; use `.pdf`.
- File too large → crop ≤40 MB; merge ≤25 MB per file.
- Empty / no pages → PDF may be protected or empty; re-download from the marketplace.
- Crop looks wrong after marketplace PDF layout change → re-download a fresh label PDF and try again; if still wrong, create a Support Ticket with marketplace name, printer mode, and a screenshot (do not paste passwords).
- Tool missing / redirected to Subscription → recharge or activate a plan that includes Label tools.$kb$,
    'label,labels,crop,label crop,shipping label,flipkart label,meesho label,amazon label,merge pdf,thermal,a4,invoice,pdf,prepare shipping labels',
    'TECHNICAL',
    TRUE,
    TRUE,
    12
),
(
    'trending-products-guide',
    'en',
    'Trending products research (Meesho, Flipkart, Amazon)',
    'How sellers research in-demand marketplace listings with Trending: open path, filters, what each card shows, limits, and difference from Shoot.',
    $kb$Catalog Studio **Trending products** is marketplace **research**. It shows ranked listings from **Flipkart**, **Amazon**, and **Meesho** so you can decide what to sell. It does **not** create your catalog listing, does **not** generate AI photos, and does **not** place marketplace orders.

## Where to open
1. Sign in to Catalog Studio.
2. Open **Seller tools → Trending products** (also on the Dashboard quick actions).
3. URL: `/trending`
4. Login and an active trial/paid plan are required. If the account **requires recharge**, Trending is blocked until Subscription is renewed. Tutorial-only workspaces may hide Trending.

## How to use it
1. Pick a marketplace tab: **Flipkart** (default), **Amazon**, or **Meesho**.
2. Use the left category panel: **All products**, search categories, or pick a parent/subcategory (Kurti/Saree, Men, Kids, Home, Beauty, Electronics, and more).
3. Browse product cards (10 per page). Use **Previous 10** / **Show next 10** (up to about 200 products for that marketplace + category path).
4. Click **Open listing** to open the live marketplace product page in a new tab.

## What each product card shows
- Rank on the current page (#1, #2, …)
- Image, title, optional brand
- Price and MRP (when available)
- Rating and review count (when available)
- Link to the external marketplace listing

Trending does **not** show GST/HSN, Catalog Studio inventory, demand scores, or “add to my catalog”.

## Saved vs latest listings
- Your last **10 results per marketplace + category** can be saved so reopening may show **“Showing your saved 10…”** without calling the marketplace again.
- Fresh fetches show **“Latest listings for this page.”**
- Marketplace feeds may be cached for a few hours on the platform side.

## Trending vs other tools
| Need | Open |
|------|------|
| Research hot products | **Trending products** (`/trending`) |
| AI catalog / model photos from your garment | **Shoot** (`/shoot`) |
| AI titles & attributes from your product photos | **Product analysis** (`/products/analyze`) |
| Estimate Meesho margins | **Meesho profit calculator** (`/tools/meesho-calculator`) |

## Plans
Subscription cards list **Trending products** quotas (or unlimited on higher plans). Access also requires an entitled (active) account.

## Troubleshooting
- Empty category → try **All products** or another category; marketplace feed may be temporarily thin.
- Stale cards → note whether UI says saved vs latest; switch category or wait and retry.
- Page redirects to Subscription → recharge / activate plan.
- Still stuck → create a Support Ticket with marketplace, category, and approximate time (no passwords).$kb$,
    'trending,products,bestseller,best seller,viral,demand,research,meesho,flipkart,amazon,category,rank,open listing',
    'PRODUCTS',
    TRUE,
    TRUE,
    15
),
(
    'meesho-profit-calculator',
    'en',
    'Meesho profit calculator',
    'Estimate per-order and monthly Meesho profit: costs, GST, commission, shipping, packing, Return % or ₹, RTO % or ₹, ads, and buyer price.',
    $kb$The **Meesho profit calculator** estimates selling economics before you list. It is a planning tool only — it does **not** place Meesho orders, sync stock, or change your subscription.

## Where to open
1. Logged in: **Seller tools → Meesho calculator** (or Profit calculator) → `/tools/meesho-calculator`
2. Public guest page: `/calculator` (same math)
3. Feature may be gated by plan / feature access (`meesho_calculator`).

## Inputs (what each field means)
- **Product category** — auto-fills a typical **shipping charge** for that category (you can still edit shipping).
- **Selling price (₹)** — your Meesho selling price for the SKU.
- **Your product cost (₹)** — landed cost of the product.
- **GST on products (%)** — GST rate applied on selling price in the estimate.
- **Commission (%)** — marketplace commission on selling price.
- **Shipping charge (₹)** — charge used for **Meesho buyer price** (selling + shipping). Buyer pays this total; shipping is not subtracted again from the profit line the same way as product cost.
- **Packing (₹)** — packing cost per order.
- **Return** — customer-return cost. Toggle **%** or **₹**:
  - **%** = share of **selling price** (example: 20% of ₹280 = ₹56).
  - **₹** = flat return cost per order.
- **RTO return** — RTO-related cost. Toggle **%** or **₹**:
  - **%** = share of **packing** (example: 10% of ₹5 packing = ₹0.50).
  - **₹** = flat RTO cost per order.
- **Ads (₹)** — ad spend allocated per order.
- **I am GST registered** — when checked, the estimate adds ITC (input tax credit) back for the GST amount shown.
- **In a day sell** — daily units; monthly units = **30 × daily**.

Switching Return/RTO between **%** and **₹** keeps the same rupee cost so the estimate does not jump.

## How profit is calculated (per order)
1. Commission = selling × commission%
2. GST = selling × GST%
3. Return cost = selling × return% **or** flat ₹
4. RTO cost = packing × rto% **or** flat ₹
5. Profit ≈ selling − commission − ads − GST − return − product cost − packing − RTO
6. If GST registered: profit ≈ profit + GST (ITC claimed)
7. Margin % = profit ÷ selling × 100
8. Meesho buyer price = selling + shipping
9. Monthly revenue ≈ monthly units × selling; monthly profit ≈ monthly units × profit

## Reading the estimate panel
- Lines with − show costs deducted.
- **Profit & loss approx** shows rupees and margin %.
- **Meesho buyer price** = selling + shipping.
- Lower cards show monthly revenue and monthly profit for 30 × daily units.

## Common seller questions
- “Why is profit low?” — check return %, RTO, ads, product cost, and commission; try Return/RTO in ₹ if you know exact costs.
- “What is buyer price?” — what the buyer sees: selling price + shipping charge.
- “Does this update Meesho?” — No. It only estimates.

## Troubleshooting
- Numbers look wrong → confirm whether Return/RTO are in **%** or **₹**.
- Menu missing → check Subscription / feature access for Meesho calculator.
- Need help with a specific SKU margin → create a Support Ticket with selling price and cost (no passwords).$kb$,
    'calculator,meesho,profit,commission,margin,gst,shipping,packing,return,rto,ads,buyer price,percent,rupees',
    'PRODUCTS',
    TRUE,
    TRUE,
    25
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    category = COALESCE(EXCLUDED.category, support_knowledge_articles.category),
    active = TRUE,
    verified = TRUE,
    sort_order = EXCLUDED.sort_order;

-- Keep legacy slug accurate: shipping label crop + clear extension separation.
UPDATE support_knowledge_articles
SET
    title = 'Labels crop tools and Chrome extension (overview)',
    summary = 'Shipping-label PDF crop/merge under Label tools; Chrome extension is separate Meesho listing autofill.',
    body = $kb$Use **Seller tools → Label tools** for Flipkart / Meesho / Amazon **shipping-label PDF crop** and **Merge PDF**. Full steps, limits, and troubleshooting are in the article **Shipping label crop: Flipkart, Meesho, Amazon, and Merge PDF**.

**Chrome extension** is separate: **Seller tools → Extension**. It autofills Meesho listing fields (GST, HSN, packer) while you are signed in. It does **not** crop shipping-label PDFs.

If crop quality fails or extension pairing fails, create a Technical support ticket with browser name/version and steps (never share passwords).$kb$,
    tags = 'labels,crop,extension,autofill,shipping label,merge pdf,chrome',
    active = TRUE,
    verified = TRUE
WHERE slug = 'labels-crop-extension';
