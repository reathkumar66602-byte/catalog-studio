-- Add Refer & Earn knowledge base article so AI chat answers referral questions accurately.
INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, active, verified)
VALUES (
    'refer-and-earn',
    'en',
    'Refer & Earn and reward coupons',
    'How to invite sellers with your referral link/code and redeem reward coupons at checkout.',
    'How to use Refer & Earn in Catalog Studio:
1. Open Account -> Refer & Earn from the left sidebar.
2. Copy your unique referral code or referral link and share it with other sellers.
3. When a referred seller registers using your link/code and completes a paid subscription, a reward coupon is issued to your account.
4. On the Subscription checkout page, select your reward coupon from the "Coupon / Referral reward code" dropdown (or enter the code) to apply the discount before paying.',
    'refer,referral,refer and earn,reward,coupon,discount,invite,promo',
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
