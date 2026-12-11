-- Complete Knowledge Base articles for all Catalog Studio features so AI Support Chat
-- gives accurate, step-by-step answers in the user's selected language.

INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, active, verified)
VALUES
(
    'supplier-store-setup',
    'en',
    'How to create a Supplier Store on Live Stock',
    'Step-by-step guide to creating a wholesale supplier store, GSTIN verification, listing products, and managing wholesale orders.',
    'How to create a Supplier Store (Live Stock) in Catalog Studio:
1. Activate a Supplier subscription plan (Supplier Quarterly, Half-Yearly, or Yearly) under Account -> Subscription.
2. Open Live Stock -> My Supplier Store from the left sidebar.
3. Enter your 15-digit GSTIN and verify it. Your store name is automatically locked to your verified GST trade name.
4. Complete your store profile (business address, contact details, categories, and logo).
5. Add wholesale products with pricing tiers, MOQ (minimum order quantity), stock levels, and product photos.
6. Optional: Create store discount coupons under Supplier Coupons (subject to admin approval).
7. Track incoming retailer orders, update dispatch status, and generate wholesale bills directly from Live Stock.',
    'supplier,create supplier,supplier account,supplier store,live stock,wholesale,gstin,trade name,moq,store coupons,wholesale orders',
    TRUE,
    TRUE
),
(
    'google-signin-and-account',
    'en',
    'Google Sign-In, switching accounts, and staying signed in',
    'How Google Sign-In works, linking existing email accounts, switching between multiple Google accounts, and 30-day session persistence.',
    'Account sign-in and Google Sign-In in Catalog Studio:
- You can sign in or register using Continue with Google on the Login, Register, and Forgot Password pages.
- If you already registered with the same email and password, signing in with Google automatically links your Google account to your existing workspace.
- Sessions stay active for up to 30 days using automatic refresh tokens so you do not need to re-enter your password every time.
- To switch between two Google accounts on mobile/web: click Logout in the sidebar, then tap Continue with Google on the login screen to pick the other account.
- Change your preferred language anytime from the top-right language dropdown or Account -> Settings.',
    'google,google sign in,login,register,switch account,logout,password,refresh token,session,language,locale',
    TRUE,
    TRUE
),
(
    'promo-campaigns',
    'en',
    'Promotional Campaigns (WhatsApp, SMS, and Email)',
    'How to create targeted promotional campaigns by state, city, or category, pay via Cashfree, and track delivery.',
    'Promotional Campaigns in Catalog Studio:
1. Open Campaigns -> Promo Campaigns from the left sidebar.
2. Click Create Campaign, choose your channel (WhatsApp, SMS, or Email), and write your promotional message.
3. Pick your target audience by state, city, or buyer shopping interests and preview the estimated audience reach and price.
4. Complete payment securely via Cashfree.
5. Campaigns go through quick admin review before dispatch. If a campaign is rejected, the payment is refunded automatically.',
    'campaign,promo campaign,marketing,whatsapp campaign,sms,email campaign,audience,targeting,refund,reach',
    TRUE,
    TRUE
),
(
    'ai-product-analysis',
    'en',
    'AI Product Analysis and Listing Copy Generator',
    'Upload product photos to generate SEO titles, bullet points, descriptions, and marketplace attributes for Meesho, Flipkart, and Amazon.',
    'AI Product Analysis in Catalog Studio:
1. Open Seller tools -> Product analysis (or Quick actions -> Product analysis).
2. Upload one or more product photos and select your target marketplace (Meesho, Flipkart, or Amazon).
3. Catalog Studio AI generates an SEO-optimized title, description, key attributes, and category suggestions.
4. Review and save the listing to your Products catalog, or view past runs under Analysis History.
5. Each run uses your monthly photo analysis quota based on your active subscription plan.',
    'ai analysis,product analysis,listing generator,seo title,description,analysis history,photo analysis,quota',
    TRUE,
    TRUE
),
(
    'sales-analytics-and-reports',
    'en',
    'Sales Analytics and Dashboard KPIs',
    'Track 30-day revenue, average order value, order volume, marketplace breakdown, and low-stock SKUs.',
    'Sales Analytics in Catalog Studio:
- Open OMS & Inventory -> Sales analytics (or Dashboard) to view 30-day revenue, order count, average order value (AOV), and low-stock SKU alerts.
- Filter by marketplace (Meesho, Flipkart, Amazon, Myntra) and date range to monitor growth and identify top-performing SKUs.',
    'analytics,sales analytics,revenue,aov,average order value,dashboard,kpi,reports,low stock',
    TRUE,
    TRUE
),
(
    'marketplace-myntra',
    'en',
    'Myntra Partner Connection and OMS',
    'How to connect your Myntra seller account for order sync and inventory updates.',
    'Myntra Partner integration in Catalog Studio:
1. Open OMS & Inventory -> Marketplaces and select the Myntra Partner panel.
2. Enter your Myntra merchant ID and API credentials obtained from the Myntra Partner portal.
3. Once connected, Catalog Studio syncs Myntra orders into your OMS board and supports inventory updates.
Never share your API secrets in support chat.',
    'myntra,myntra partner,marketplace,oms,merchant id,orders,inventory sync',
    TRUE,
    TRUE
),
(
    'coupons-and-checkout',
    'en',
    'Subscription Checkout, Coupons, and Cashfree Payments',
    'How to apply promo or referral reward coupons, pay securely via Cashfree UPI/cards/netbanking, and verify activation.',
    'Subscription checkout and coupons:
1. Open Account -> Subscription and choose a plan (Basic, Plus, Starter, Pro, Business, Photo Shoot, or Supplier plans).
2. On the Checkout page, select a reward coupon from the dropdown or enter a promo code to apply your discount.
3. Enter your 10-digit Indian mobile number and click Pay securely.
4. Complete payment on Cashfree using UPI, card, or netbanking.
5. Your plan activates automatically within seconds once Cashfree confirms payment.',
    'checkout,cashfree,payment,upi,card,netbanking,coupon,promo code,discount,subscription,activation',
    TRUE,
    TRUE
),
(
    'billing-address-and-invoices',
    'en',
    'Billing Address and GST Tax Invoices',
    'How to add your business billing address and GSTIN and download GST tax invoices from Transactions.',
    'Billing Address and Tax Invoices:
1. Open Account -> Billing address to save your business name, address, state, and optional GSTIN for GST input credit.
2. Open Account -> Transactions to view all subscription payments and download your PDF Tax Invoice for any completed payment.',
    'billing address,invoice,tax invoice,gst invoice,transactions,receipt,pdf,download',
    TRUE,
    TRUE
),
(
    'shopping-interests-and-buyers',
    'en',
    'Shopping Interests and Wholesale Buying on Live Stock',
    'How retailers set shopping interests, browse verified supplier catalogs, and place wholesale orders.',
    'Wholesale buying on Live Stock:
1. Open Account -> Shopping interests to select the product categories you buy or sell.
2. Open Live Stock to browse verified GST-registered supplier stores and live wholesale inventory.
3. View product details, MOQ, and tiered pricing, apply available store discounts, and place wholesale orders.
4. Track order status and receive goods directly into your Catalog Studio inventory.',
    'shopping interests,buyer,retailer,live stock,wholesale buying,browse suppliers,goods receipt',
    TRUE,
    TRUE
),
(
    'support-ai-and-tickets',
    'en',
    'AI Support Chat, Languages, Chat Retention, and Support Tickets',
    'How to use AI Support Chat in 12 languages, 7-day chat history retention, and when to create a Support Ticket.',
    'Support in Catalog Studio:
- Open Account -> Support to use AI Chat or My tickets.
- AI Chat supports 12 languages (English, Hindi, Bengali, Marathi, Tamil, Kannada, Punjabi, Gujarati, Odia, Urdu, Japanese, Chinese). Select your language from the dropdown above the chat.
- For privacy and performance, user AI chat history is automatically purged after 7 days.
- If you need human assistance (billing issues, account changes, or order disputes), click Create a Support Ticket and attach screenshots if helpful.',
    'support,ai chat,ticket,support ticket,history,purge,7 days,language,hindi,help',
    TRUE,
    TRUE
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    active = TRUE,
    verified = TRUE;
