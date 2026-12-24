-- Paid-plan expiry keeps records readable; admin expiry notices are audited.
-- Bill files themselves stay in supplier-service and are retained for 6 years.

CREATE INDEX IF NOT EXISTS idx_subscriptions_status_end
    ON subscriptions (status, end_date);

CREATE INDEX IF NOT EXISTS idx_subscriptions_user_created
    ON subscriptions (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS subscription_expiry_notices (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    sent_by_user_id BIGINT REFERENCES users (id) ON DELETE SET NULL,
    plan_name       VARCHAR(40) NOT NULL,
    end_date        DATE NOT NULL,
    days_left       INT NOT NULL,
    sent_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_subscription_expiry_notices_user_sent
    ON subscription_expiry_notices (user_id, sent_at DESC);

INSERT INTO email_templates (slug, name, subject, html_body, text_body, variables_json, enabled)
VALUES
(
    'subscription-expiring-soon',
    'Subscription expiring soon',
    'Your Catalog Studio {{plan}} plan ends in {{daysLeft}} day(s)',
    $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Your plan is ending soon</h1>
    <p style="margin:0 0 16px;color:#334155;line-height:1.6;">Hi {{name}}, your <strong>{{plan}}</strong> plan ends on <strong>{{endDate}}</strong> ({{daysLeft}} day(s) left).</p>
    <p style="margin:0 0 16px;color:#334155;line-height:1.6;">Renew before the end date to keep creating bills, updating stock, and using paid tools. After expiry you can still sign in, view records, and download GST bills.</p>
    <p style="margin:0 0 20px;">
      <a href="{{loginLink}}" style="display:inline-block;background:#0f766e;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;font-weight:600;">Renew plan</a>
    </p>
    <p style="margin:0;color:#64748b;font-size:13px;">This reminder was sent to {{email}}.</p>
  </div>
</div>
$html$,
    'Hi {{name}}, your Catalog Studio {{plan}} plan ends on {{endDate}} ({{daysLeft}} day(s) left). Renew here: {{loginLink}}',
    '["name","email","plan","endDate","daysLeft","loginLink","appName"]'::jsonb,
    TRUE
)
ON CONFLICT (slug) DO NOTHING;
