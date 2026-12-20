-- Store team roles and staff login. Support chat answers in the user's language
-- from this English article (RAG + keyword retrieval).

INSERT INTO support_knowledge_articles
    (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'supplier-store-team-roles',
    'en',
    'Supplier store team: manager, billing clerk, inventory clerk',
    'How store owners invite staff, which menus each role can open, why staff do not buy a Subscription, and what to do if a store menu opens the plan page.',
    $kb$Catalog Studio **Supplier store team** lets a store owner invite staff to work inside that wholesale store. Staff **do not buy a seller Subscription**. They inherit the **store owner’s supplier plan** for that store only.

Ask Support in any dashboard language (Hindi, English, Bengali, Tamil, and other supported locales). Support answers in the language you use.

## Who can invite staff
1. Sign in as the **store owner**.
2. Open **Supplier store → Store team**.
3. Invite by email and choose a role: **Store manager**, **Billing clerk**, or **Inventory clerk**.
4. Catalog Studio emails a temporary password and a reset link. The staff user sets a password, then signs in.

Only the **store owner** can invite, change roles, or remove staff. A store manager cannot manage the team.

If the invited email is new, Catalog Studio creates a **store staff** login. That login is for the store workspace. It is not a seller plan.

## What each role can open
**Store owner**
- Full store: profile, products, stock, orders, bills, coupons, khata, team, and store deletion.

**Store manager**
- Store profile (edit), products and inventory, orders, bills, coupons, and Khata & Stock Book.
- Cannot manage Store team and cannot delete the store.

**Billing clerk**
- Store profile (view), Store orders, and Store bills.
- Cannot open products/inventory, coupons, khata, or Store team.

**Inventory clerk**
- Store profile (view), Supplier inventory (products and stock), and Khata & Stock Book.
- Cannot open orders, bills, coupons, or Store team.

Menus the role cannot use are hidden. If someone opens a blocked page by URL, Catalog Studio shows a permission message. It does not ask staff to buy a plan.

## Staff login, Subscription, and “Choose a plan”
- After sign-in, store staff should land on **Dashboard**, not **Account → Subscription**.
- **Subscription** is hidden for store staff. Staff do **not** recharge Catalog Studio seller plans.
- Clicking **Supplier store**, inventory, orders, bills, coupons, or khata should open that store tool when the role allows it.
- If a staff user sees **Choose a plan** or is sent to Subscription after clicking a store menu, that is incorrect. Ask them to refresh, sign out, and sign in again. If it continues, create a Support Ticket with the staff email, store name, and role. Do not ask the staff user to pay for a seller plan.

Staff seller tools (Trending, Shoot, OMS inventory, Live Stock buying, campaign tools) stay hidden. Those belong to a seller workspace, not a store seat.

## Owner plan inactive
Staff access follows the **owner’s** supplier plan.
- If the owner plan is active, allowed staff tools work.
- If the owner plan expires, staff see **Store plan is inactive** and should ask the **store owner** to recharge. Staff should not open Subscription to pay.

## Existing seller invited as staff
If an email already has an active seller workspace, that seller keeps their own seller tools and Subscription. Store menus still follow the assigned store role.

## Common questions
- **Does the store manager need Supplier Quarterly / Half-Yearly / Yearly?** No. The owner’s supplier plan covers the store seat.
- **Can a billing clerk add products?** No. Ask the owner to assign Inventory clerk or Store manager.
- **Can an inventory clerk accept orders or download bills?** No. Ask the owner to assign Billing clerk or Store manager.
- **Staff cannot sign in.** Use the invite email, reset the password from the invite link, and sign in again. The owner can re-invite if the first email expired.
- **Wrong role.** The store owner opens Store team and changes the role.

## Support ticket details
Include: staff email, store name, assigned role, the menu they clicked, and a screenshot. Never send passwords or OTP codes.
$kb$,
    'store team,store manager,billing clerk,inventory clerk,staff,invite staff,team member,supplier store,subscription hidden,choose a plan,store seat,owner plan,role access,स्टोर मैनेजर,बिलिंग क्लर्क,इन्वेंटरी क्लर्क,टीम',
    'ACCOUNT',
    TRUE,
    TRUE,
    14
);
