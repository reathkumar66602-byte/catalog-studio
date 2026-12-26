-- Update Refer & Earn KB article for 50% referral reward across all payment types.
INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, active, verified)
VALUES (
    'refer-and-earn',
    'en',
    'Refer & Earn and 50% reward coupons',
    'How to invite sellers with your referral link/code and redeem 1-time 50% off reward coupons on any Catalog Studio payment.',
    'How to use Refer & Earn in Catalog Studio:
1. Open Account -> Refer & Earn from the left sidebar.
2. Copy your unique referral code or referral link and share it with other sellers.
3. When a referred seller registers using your link/code and verifies their account, a 1-time 50% off reward coupon is unlocked in your account (or the rate configured by admin).
4. Apply your reward coupon at checkout on any Catalog Studio payment: Subscriptions, Promoted Campaigns, Extra Store Staff Seats, or Wholesale Store orders.
5. Each reward coupon is single-use and automatically released if an online payment fails or is cancelled.',
    'refer,referral,refer and earn,reward,coupon,discount,50%,invite,promo,store seats,wholesale,subscription',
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
