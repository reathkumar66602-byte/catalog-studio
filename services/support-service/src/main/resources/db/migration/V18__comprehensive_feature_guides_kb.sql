-- Comprehensive, enterprise-grade feature guides for all Catalog Studio feeds:
-- What it is, Who uses it, Key benefits, Step-by-step usage, and Related tools.
-- Covers OMS, Manual Bill, Store Create, Store Inventory, Central Inventory,
-- Store Users/Team, Store Secret Key / Bill Lock, Label Crop, Trending Products,
-- Product Photo Shoot, Chrome Extension, Profit Calculator, Supplier Coupons,
-- Refer & Earn, and App Guide / Tutorials.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'oms-order-management-guide',
    'en',
    'OMS (Order Management System / Order Manager): What it is, benefits, and how to use',
    'Unified marketplace order dashboard for Flipkart, Amazon, Meesho, and Myntra with courier shipping (Shiprocket, Delhivery, Manual) and Central Inventory sync.',
    $kb$**OMS (Order Management System / Order Manager)** is Catalog Studio's central order dashboard (`/orders`) that brings marketplace orders from **Flipkart, Amazon, Meesho, and Myntra** into one workspace.

## Who uses it
- Multi-channel e-commerce sellers, operations teams, and dispatch staff fulfilling daily online orders.

## Key benefits
- **One unified screen** instead of switching across 4 separate seller panels.
- **Faster order dispatch** with channel filtering (`ALL`, `FLIPKART`, `AMAZON`, `MEESHO`) and 1-click order sync.
- **Integrated courier creation** (Shiprocket, Delhivery, or Manual) with AWB and label status tracking.
- **Connected with Central Inventory (`/inventory`)** so stock counts stay accurate and overselling is reduced.

## How to use OMS step by step
1. Connect your seller accounts under **OMS & Inventory → Marketplaces** (`/marketplaces`).
2. Open **OMS & Inventory → Order Manager** (`/orders`).
3. Choose a marketplace channel tab and click **Sync orders**.
4. Select a courier provider (`Shiprocket`, `Delhivery`, or `Manual`) to book shipments and download courier labels.
5. Use listing sync to push variant price and stock updates from Central Inventory to your connected channels.

## Related tools
- For cropping marketplace shipping-label PDFs (4×6 thermal or A4), use **Seller tools → Label tools** (`/tools/labels`).
- For wholesale B2B orders, open **Live Stock → Wholesale orders** or **Supplier → Orders**.$kb$,
    'oms,order manager,order management,orders,courier,shiprocket,delhivery,awb,dispatch,fulfilment,flipkart,amazon,meesho,myntra,sync orders',
    'ORDERS',
    TRUE,
    TRUE,
    11
),
(
    'manual-bill-offline-billing-guide',
    'en',
    'Manual Bill (Offline & Walk-in GST Billing): What it is, benefits, and how to use',
    'Create instant GST PDF invoices for walk-in, phone, or WhatsApp buyers with automatic stock deduction from Supplier Inventory.',
    $kb$**Manual Bill** lets wholesale suppliers generate instant GST tax invoices for offline, walk-in, phone, or WhatsApp buyers while automatically deducting sold quantities from the exact same **Supplier Inventory** used by **Live Stock**.

## Who uses it
- Wholesale suppliers, shopkeepers, store managers, and billing clerks who sell both offline (shop counter / WhatsApp) and online (Live Stock).

## Key benefits
- **One unified stock**: every offline bill immediately deducts from live inventory — zero double-entry and no overselling.
- **Instant GST PDF invoice**: print, download, share on WhatsApp, or auto-email directly to the buyer.
- **Automatic accounting flow**: every manual bill flows into **Store Bills** (`/supplier/bills`), **GSTR-1 Excel export**, **Party Khata** (credit/udhaar), and the **Stock Ledger**.
- **Works even when Bill Lock is locked**: checkout and new manual billing never stop when the owner locks past totals.

## How to use Manual Bill step by step
1. Open **Supplier → Supplier Inventory** (`/supplier/inventory`) and click **Manual bill**.
2. Select products and colour/size variants from your store stock and enter quantities.
3. Set the GST % and enter buyer details (enter buyer email to send the PDF automatically, or leave blank for offline PDF/WhatsApp sharing).
4. Click **Create bill, deduct stock & save PDF**.
5. Download, filter, or export to Excel / GSTR-1 anytime from **Supplier → Store Bills** (`/supplier/bills`).

## Good to know
- Products saved in Supplier Inventory without ticking **Publish to Live Stock online now** can still be billed offline using Manual Bill.
- Do not confuse Manual Bill with your Catalog Studio plan subscription (`/subscription`).$kb$,
    'manual bill,offline bill,walk-in bill,kacha bill,manual billing,offline billing,gst bill,pdf invoice,deduct stock,supplier inventory,store bills,gstr-1',
    'PRODUCTS',
    TRUE,
    TRUE,
    13
),
(
    'supplier-store-setup',
    'en',
    'Create Supplier Store (Wholesale Store Setup): What it is, benefits, and steps',
    'How manufacturers and wholesalers create a GSTIN-verified B2B supplier store on Live Stock with encrypted bank details and return/exchange policies.',
    $kb$**Supplier Store** (`/supplier/store`) is your verified B2B wholesale storefront on Catalog Studio's **Live Stock** marketplace and your back-office for offline **Manual Bills**, GST billing, **Party Khata**, and store staff management.

## Who uses it
- Manufacturers, wholesalers, distributors, and GST-registered B2B suppliers.

## Key benefits
- **Verified 15-digit GSTIN badge** builds instant trust with retailers; your store name automatically locks to your verified GST trade name.
- **Online + Offline from one store**: run online Live Stock orders and walk-in Manual Bills from one unified inventory.
- **Complete wholesale toolkit**: GST PDF invoices, GSTR-1 Excel export, Party Khata (udhaar), store discount coupons, and **3 free staff seats** included.
- **Enterprise security**: bank account and PAN are encrypted per store, and bank edits require OTP verification.

## How to create your Supplier Store step by step
1. Activate a Supplier plan under **Account → Subscription** (`/subscription`).
2. Open **Supplier → Supplier Store** (`/supplier/store`).
3. Enter your **15-digit GSTIN** and verify it (your trade/legal name and state populate automatically).
4. Complete your store profile: address, pincode, phone, email, default GST %, wholesale categories, and return/exchange policies.
5. Add your store bank account details (shown on buyer invoices for UPI/NEFT payments) and save.
6. Next, open **Supplier → Supplier Inventory** (`/supplier/inventory`) to add or reuse products, publish to Live Stock, or start creating Manual Bills.$kb$,
    'store create,create store,supplier store,create supplier,supplier account,setup store,gstin,trade name,wholesale store,live stock,bank details,return policy',
    'PRODUCTS',
    TRUE,
    TRUE,
    14
),
(
    'chrome-extension-autofill-guide',
    'en',
    'Catalog Studio Chrome Extension (Meesho Listing Autofill): Benefits and setup',
    'Pair the Chrome extension with your workspace to autofill Meesho catalog listings, GST, HSN, packer details, price rules, packaging, and keywords.',
    $kb$The **Catalog Studio Chrome Extension** (`/extension`) is a browser companion that automatically fills Meesho supplier catalog upload forms directly from your Catalog Studio workspace.

## Who uses it
- Meesho sellers and catalog operators uploading new SKUs daily who want fast, error-free listings.

## Key benefits
- **Saves 80%+ listing time** by autofilling titles, descriptions, GST, HSN, packer details, keywords, price rules, and packaging dimensions.
- **Eliminates copy-paste mistakes** across bulk catalog uploads.
- **Workspace defaults stay synced**: save your return cut, MRP multiplier, default inventory, packaging dimensions/weight, and keywords once.
- **Enterprise device control**: pair Chrome securely with a generated pairing key, lock to your shop, and click **Revoke** anytime to disconnect a browser.

## How to set up and use the Chrome Extension
1. Install the Catalog Studio Chrome extension in Google Chrome.
2. Sign in to Catalog Studio and open **Seller tools → Extension** (`/extension`).
3. Configure your default **Price rules**, **Packaging dimensions/weight**, and **Keywords**, then click **Save**.
4. Click **Generate pairing key**, copy it, and paste it into the Chrome extension to pair your browser.
5. Open your Meesho supplier catalog upload screen and use the extension to autofill fields straight from Catalog Studio.
6. Manage connected devices or click **Revoke** anytime on `/extension`.

## Important distinction
- The Chrome extension is for **Meesho listing autofill only**. It does **not** crop shipping-label PDFs — use **Seller tools → Label tools** (`/tools/labels`) for shipping-label crop.$kb$,
    'chrome extension,extension,chrome,autofill,meesho autofill,pairing key,device revoke,price rule,packaging,hsn,gst,packer,browser plugin',
    'TECHNICAL',
    TRUE,
    TRUE,
    15
),
(
    'product-shoot-guide',
    'en',
    'Product Photo Shoot (AI Catalog Photography): What it is, benefits, and steps',
    'Generate studio-quality AI catalog photos for Meesho (Indian lifestyle) and Flipkart/Amazon (pure white RGB 255,255,255) directly from phone photos.',
    $kb$**Product Photo Shoot** (`/shoot`) turns simple phone photos of your garment or product into studio-quality AI catalog images ready for **Meesho, Flipkart, Amazon, and Live Stock**.

## Who uses it
- Apparel, ethnicwear, footwear, and product sellers who want professional model & catalog photos without hiring studios or photographers.

## Key benefits
- **Massive cost and time savings** compared to physical model and studio shoots.
- **Marketplace-matched backgrounds**: styled Indian lifestyle scenes for **Meesho** (`Auto`, `Festive home`, `Living room`, `Courtyard`) OR pure white `RGB 255, 255, 255` backgrounds for **Flipkart & Amazon**.
- **Flexible upload & camera**: upload Front, optional Back, or Combo (up to 6 photos), or snap directly with **Use camera**.
- **1-click handoff to listing**: click **Analyze once → Central Inventory & Channels** right after Shoot finishes to generate SEO listings and publish everywhere.

## How to use Product Photo Shoot step by step
1. Open **Seller tools → Shoot** (`/shoot`).
2. Upload product photos or snap with **Use camera** (`Front`, optional `Back`, or `Combo`).
3. Pick the model age and angles (`Front`, `Back`, `Side`, `Shop shot`).
4. Leave **Flipkart / Amazon** unchecked for Meesho lifestyle scenes, OR tick **Flipkart / Amazon** for pure white catalog photos.
5. Click **Generate catalog photos**, download the results, or click **Analyze once → Central Inventory & Channels**.

## Good to know
- Uses your active plan's photo quota (recharge under **Account → Subscription** if blocked).
- Separate from **Trending products** (`/trending`) and **Label crop** (`/tools/labels`).$kb$,
    'photo shoot,photoshoot,product shoot,shoot,ai photo,ai catalog photo,studio photo,model photo,white background,lifestyle background,camera,quota',
    'TECHNICAL',
    TRUE,
    TRUE,
    16
),
(
    'store-secret-key-bill-lock-security',
    'en',
    'Store Secret Key (Optional Bill Lock) & Data Security: Benefits, setup, recovery, and key rotation',
    'How Catalog Studio protects passwords (BCrypt), encrypts PAN/bank/marketplace secrets, and lets owners seal bill & khata totals with a Store Secret Key (Optional Bill Lock).',
    $kb$Catalog Studio protects your store with multi-layer encryption and an optional **Store Secret Key (Optional Bill Lock)** under **Settings → Data security** (`/settings/security`). Catalog Studio does **not** use HashiCorp Vault.

## Who uses it
- Every seller gets automatic account & encryption locks.
- Privacy-conscious wholesale store owners turn on **Optional Bill Lock** when they want bill and khata rupee totals sealed with their own offline secret key.

## Key benefits
- **BCrypt password hashing**: staff can never read or email your original password.
- **Per-store encryption**: PAN, bank account, buyer refund account, and marketplace secrets are encrypted; admin screens show only masked bank numbers.
- **Zero-trust bill privacy**: once Optional Bill Lock is confirmed, even Catalog Studio staff cannot see sealed bill or khata rupee totals without your key (unless you explicitly create a 2-hour support grant).
- **Non-stop billing**: checkout and new Manual Bills continue working smoothly while bills are locked.

## How to turn on Store Secret Key (Optional Bill Lock)
1. Sign in as the store owner and open **Settings → Data security** (`/settings/security`).
2. In **Optional bill lock**, tap **Turn on bill lock**.
3. Copy and save both the **store bill key** and **recovery codes** offline (shown once only).
4. Tick **I saved the store bill key and recovery codes offline**, paste the bill key to confirm, and tap **Confirm and seal bills**.
5. Tap **Lock bills now** to test — opening **Supplier → Bills** will ask for your key.
6. To view bills, PDF, Excel, or GSTR-1: enter the store bill key and tap **Unlock bills**, then **Lock bills now** when finished.

## Recovery & rotating the Store Secret Key
- If you lose the key, enter an unused recovery code, tap **Use recovery code**, and rotate the key immediately. If both the key and all recovery codes are lost after confirmation, Catalog Studio cannot restore sealed totals.
- To rotate: open **Settings → Data security** → unlock (or use recovery code) → tap **Key options** → tap **Rotate key** and save the new key and recovery codes offline. Old keys stop working immediately.
- Never paste a password, OTP, or store secret key in support chat.$kb$,
    'store secret key,secret key,bill key,bill lock,optional bill lock,store key,data security,security,encrypt,encryption,recovery code,rotate key,bcrypt,hashicorp,vault,seal bills,support grant',
    'ACCOUNT',
    TRUE,
    TRUE,
    9
),
(
    'supplier-store-coupons-guide',
    'en',
    'Supplier Store Coupons: Wholesale discount codes for Live Stock',
    'How wholesale store owners and store managers create store discount coupons to attract repeat bulk orders on Live Stock.',
    $kb$**Supplier Store Coupons** (`/supplier/coupons`) let wholesale store owners and Store Managers offer store-specific discount codes to buyers ordering on **Live Stock**.

## Who uses it
- Wholesale store owners and Store Managers (Billing Clerks and Inventory Clerks do not manage coupons).

## Key benefits
- Drives higher bulk order values, rewards loyal retailers, and helps move seasonal stock faster.
- Quick admin review ensures valid, clean offers before buyers see or apply them.

## How to use it
1. Open **Supplier → Supplier Coupons** (`/supplier/coupons`).
2. Create a coupon code with discount terms and validity.
3. Once approved, retailers can apply your coupon on Live Stock checkout.$kb$,
    'store coupons,supplier coupons,wholesale coupon,discount code,live stock coupon',
    'PRODUCTS',
    TRUE,
    TRUE,
    21
),
(
    'app-guide-and-tutorials',
    'en',
    'App Guide & E-commerce Tutorials: Step-by-step video libraries',
    'Watch built-in platform walkthrough videos in App Guide and seller growth training in E-commerce Tutorials.',
    $kb$Catalog Studio includes two video learning libraries under **Learn**:
- **App Guide (`/app-guide`)**: step-by-step walkthrough videos showing how to use every Catalog Studio feature (available to all signed-in users, including Hindi and Bengali dubbed lessons).
- **E-commerce Tutorials (`/tutorials`)**: marketplace training videos covering product selection, listing optimization, and seller operations (requires plan access).

## Who uses it
- New sellers, store staff learning their daily workflow, and business owners scaling online sales.

## How to open
1. Open **Learn → App Guide** (`/app-guide`) for feature walkthroughs.
2. Open **Learn → Tutorials** (`/tutorials`) for e-commerce training.$kb$,
    'app guide,tutorials,ecommerce tutorials,video guide,videos,learn,training,walkthrough',
    'ACCOUNT',
    TRUE,
    TRUE,
    26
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
