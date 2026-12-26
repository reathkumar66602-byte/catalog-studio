-- Support Chat KB guide for Push Notifications & Notification Bell.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'push-notifications-guide',
    'en',
    'Push Notifications: Store orders, dispatches, and new inventory alerts',
    'How to turn on instant push notifications on Android, Desktop, and iPhone for new store orders, buyer order dispatch updates, refunds, and new products added to inventory.',
    $kb$**Catalog Studio sends instant push notifications and in-app bell alerts** for your store and orders — even when the app or browser tab is closed.

## What alerts you receive
- **New Store Orders** *(for suppliers & store team)*: instant alert when a buyer places an order, submits payment proof, or requests a return/exchange.
- **Buyer Order Updates** *(for buyers)*: instant alert when your order is accepted (with GST invoice ready), declined, **dispatched (with courier & tracking number)**, fulfilled, return received, refunded, or exchange dispatched.
- **Inventory & New Live Stock Products**: alerts when a new product is added to Central or Supplier Inventory, when stock runs low (5 pcs or fewer), and when a supplier publishes a new product on **Live Stock**.

## How to turn on Push Notifications (1 tap)
1. Tap the **Bell icon** in the top-right header of Catalog Studio.
2. Tap **Enable push alerts** and choose **Allow** when your phone or browser prompts.
3. Tap **Send test alert** inside the bell menu to verify it arrives on your device right away.

## Device tips
- **Android (Chrome / Edge / installed Catalog Studio app)**: works in the background and on your lock screen automatically once you tap **Allow**.
- **Desktop (Chrome / Edge / Firefox / Safari)**: shows OS tray notifications; clicking any alert opens that exact order or inventory page.
- **iPhone / iPad (iOS 16.4+)**: first tap **Share → Add to Home Screen** in Safari, open the installed Catalog Studio icon from your Home Screen, then tap the **Bell icon → Enable push alerts**.

## Customizing or muting alerts
- Open the **Bell icon → Preferences** (gear icon) to turn individual categories on or off anytime: **New store orders**, **Order status & dispatch**, **Inventory & Live Stock**, and **Promotions**.
- When you log out, push alerts automatically unlink from that device so no one else sees your orders.$kb$,
    'push notifications,notifications,bell,new order alert,order dispatched,inventory alert,enable push,android push,iphone push,mute notifications,preferences',
    'ACCOUNT',
    TRUE,
    TRUE,
    20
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
