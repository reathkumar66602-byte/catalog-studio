-- Extra staff users are requested from Store team. Admin quotes, the owner pays,
-- then admin applies the new seat limit. Self-serve Subscription packs are closed.

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'supplier-store-staff-seat-limit',
    'en',
    'Store staff limit: 3 users, extra seat requests, and payment',
    'Default 3 staff users per supplier store, how to request extra seats, admin quote and payment link, and how admin applies the new limit after payment.',
    $kb$Each Catalog Studio supplier store can invite **3 staff users** by default. The **store owner is not counted** in those 3 seats. Staff roles are Store manager, Billing clerk, and Inventory clerk.

## Invite within the limit
1. Sign in as the store owner.
2. Open **Supplier store → Store team**.
3. Invite by email while seats remain.

## Need more than 3 staff users
1. On Store team, raise an **extra seat request** and enter how many extra users you need.
2. Admin or Super Admin sees the request with the **store number** and **store email**.
3. Admin emails the store to confirm if needed.
4. Admin enters the amount, mail description, payment-link expiry, and recipient emails, then sends the payment link.
5. The store owner signs in and pays from the emailed link.
6. After payment, Admin sees **Paid — seats pending** and applies the extra users to the store.

Admin and Super Admin can also open **Supplier stores**, see every store and its users, and increase that store’s staff seat limit.

Ask Support in any dashboard language. Support answers in the language you use.
$kb$,
    'store team,staff limit,3 users,extra seats,seat request,payment link,admin,supplier store',
    'ACCOUNT',
    TRUE,
    TRUE,
    15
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
