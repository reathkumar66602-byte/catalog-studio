-- Detailed support chat guides for Central Inventory, Multi-Channel Publishing,
-- AI Shoot -> Analyze Once flow, and Supplier Inventory add/edit/reuse workflow.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'central-inventory-multi-channel-flow',
    'en',
    'Central Inventory & Multi-Channel Publishing: Analyze once, sell everywhere',
    'Step-by-step guide to go from Product Shoot or Photo Analysis to Central Inventory, Wholesale Store, and marketplaces (Meesho, Flipkart, Amazon, Myntra) without re-analyzing.',
    $kb$**Catalog Studio uses one Central Inventory** as the single source of truth for your products and stock across **Meesho, Flipkart, Amazon, Myntra, and your Wholesale Store (Live Stock)**.

## What is Central Inventory (OMS)?
- **Central Inventory** (`/inventory`) is your master warehouse stock inside Catalog Studio.
- When you add stock once in Central Inventory, every connected marketplace (**Meesho, Flipkart, Amazon, and Myntra**) reads from that same master SKU and stock count.
- **Wholesale Store / Supplier Inventory** (`/supplier/inventory`) is your B2B wholesale catalog for online **Live Stock** buyers and offline **Manual bills**.
- You **never need to re-analyze** the same product twice: analyze once, then publish or reuse everywhere.

## Complete Step-by-Step Flow (Shoot → Analyze Once → Publish Everywhere)
1. **Create catalog photos (optional) — Product Shoot (`/shoot`)**:
   - Upload or snap photos with **Use camera** (Front, optional Back, or Combo up to 6).
   - Pick the model age and angles (`Front`, `Back`, `Side`, `Shop shot`).
   - Leave **Flipkart / Amazon** unchecked for styled **Meesho** Indian lifestyle backgrounds (`Auto`, `Festive home`, `Living room`, `Courtyard`), OR tick **Flipkart / Amazon** for pure white `RGB 255, 255, 255` catalog photos.
   - Click **Generate catalog photos**.
2. **Analyze once**:
   - Right after Shoot finishes (or from **Recent shoots**), pick your SEO style (`Meesho`, `Flipkart`, or `Amazon`) and click **Analyze once → Central Inventory & Channels**.
   - Or upload photos directly on **Product analysis** (`/products/analyze`).
   - AI fills product type, category, gender, color, pattern, material, sleeve, neck, collar, fit, occasion, style, 3–4 SEO titles, SEO keywords, and 4 marketplace descriptions.
3. **Step 1 on Review page (`/products/:id/review`) — Review & Save product details**:
   - Edit any attribute, title, keyword, or description.
   - Click **Save draft** if you want to finish later, or **Save product details** to save your master catalog entry.
4. **Step 2 on Review page — Publish to Inventory & Channels**:
   - **Choose where to save stock (checkboxes)**:
     - **Central Inventory (Master Stock)**: always included so your SKU is ready for all marketplaces.
     - **Wholesale Store (Supplier Inventory)** *(for suppliers)*: tick this to also add the product and photos to your supplier store. Pick a **Wholesale category** and optionally tick **Publish to Live Stock online now**.
   - **Choose marketplaces to list on (multi-select checkboxes)**:
     - Tick one or more channels: **Meesho**, **Flipkart**, **Amazon** (Myntra is marked Coming Soon until partner credentials are enabled).
     - Use **Select all ready** to tick all live channels in one click.
   - **Enter SKU, Size, Colour, Stock quantity, and Selling Price (₹)**.
   - Click the single primary button (**Save Stock & Publish** / **Save Stock & List on selected channels**).
   - Catalog Studio automatically saves your product edits, adds the SKU to Central Inventory, creates your Wholesale Store listing (if ticked), and pushes to every selected marketplace with a per-channel status summary.

## Connecting Marketplace Accounts
- Open **Marketplaces** (`/marketplaces`) to connect your **Meesho**, **Flipkart**, or **Amazon** seller accounts.
- For Meesho browser autofill, open **Chrome extension** (`/extension`).
- Track all synced channel listings and orders in **Order Manager** (`/orders`).$kb$,
    'central inventory,oms,multi-channel,meesho,flipkart,amazon,myntra,review page,publish,go live,analyze once,shoot to inventory,where to save stock,wholesale store',
    'MARKETPLACE',
    TRUE,
    TRUE,
    17
),
(
    'supplier-inventory-add-edit-reuse-guide',
    'en',
    'Supplier Inventory: Add, reuse analyzed products, capture photos, and edit sizes/price/stock',
    'How to add wholesale products, reuse already-analyzed products with search, remove or capture camera photos, and update size, colour, price, MRP, stock, and photos inside Edit product.',
    $kb$**Supplier Inventory** (`/supplier/inventory`) manages your Wholesale Store products for both offline **Manual bills** and online **Live Stock**.

## 1. Reuse an already-analyzed product (no re-analysis needed)
1. Open **Supplier Inventory** (`/supplier/inventory`) and click **+ Add product**.
2. In the **Reuse an already-analyzed product** panel, type into the **Search** box to find any product by name, colour, or type — even when you have 100+ analyzed products.
3. By default, **Hide already added** is ticked so products already in your store inventory do not clutter the list. Untick it anytime if you want to see and reuse an already-added product.
4. Click a product card to auto-fill its title, category, description, fabric/fit details, colour, and photos with zero extra AI quota usage.

## 2. Capturing and managing photos
- Click **Use camera** to take a product photo. After you tap **Capture photo**, the camera closes automatically and shows your photo thumbnail right away.
- To take more photos (up to 10), simply tap **Use camera** again.
- To remove any photo before saving, tap the **`×` (cross) icon** on the top-right corner of that photo thumbnail.

## 3. Editing a product (Title, Size, Colour, Price, Stock, and Photos)
1. Find the product in **Supplier Inventory** and tap **Edit**.
2. Inside **Edit product**, you can update everything in one place:
   - **Product details**: Title, Category, MRP, Description, and Product details.
   - **Sizes, Colours, Prices & Stock (Variants)**: edit Colour, Swatch, Size, Selling Price (₹), MRP (₹), and Stock quantity directly on any existing variant, click **+ Add size / variant** to add new sizes, or delete an unused variant.
   - **Photos**: remove any photo with its **`×` icon** or upload/capture new photos right inside Edit product.
3. Click **Save changes** — prices, stock totals, and Live Stock refresh automatically.

## 4. Live Stock, Manual Bill, Archive, and Delete
- **Save without publishing** (`Publish to Live Stock online now` unchecked): product stays in inventory for offline **Manual bill** only.
- **Publish**: makes the product visible online on **Live Stock** (needs at least 1 photo and 1 active variant).
- **Remove from Live Stock**: hides it from online buyers while keeping offline Manual bills working.
- **Archive**: hides from both online Live Stock and offline billing until published again.
- **Delete**: permanently removes the product and frees photo storage (blocked if the product appears on past bills/orders so invoice history stays safe — use Archive instead).$kb$,
    'supplier inventory,edit product,update size,update price,update stock,quantity,variants,remove photo,camera auto close,reuse analyzed product,search analyzed products,live stock,manual bill',
    'PRODUCTS',
    TRUE,
    TRUE,
    18
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    category = EXCLUDED.category,
    active = TRUE,
    verified = TRUE,
    sort_order = EXCLUDED.sort_order;
