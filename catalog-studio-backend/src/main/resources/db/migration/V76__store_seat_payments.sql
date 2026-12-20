-- Extra store staff seats: Cashfree payment links valid for 48 hours.
-- Request ownership stays in supplier-service; this table records the payable checkout.

CREATE TABLE IF NOT EXISTS store_seat_payments (
    id                  BIGSERIAL PRIMARY KEY,
    uuid                UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    request_uuid        UUID NOT NULL,
    store_number        BIGINT NOT NULL,
    owner_user_id       BIGINT NOT NULL REFERENCES users (id),
    extra_seats         INT NOT NULL,
    amount_inr          NUMERIC(12, 2) NOT NULL,
    order_id            VARCHAR(80) NOT NULL UNIQUE,
    payment_session_id  VARCHAR(255),
    checkout_url        TEXT,
    status              VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    gateway_payment_id  VARCHAR(80),
    expires_at          TIMESTAMPTZ NOT NULL,
    paid_at             TIMESTAMPTZ,
    created_by          BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_store_seat_payments_extra CHECK (extra_seats >= 1),
    CONSTRAINT chk_store_seat_payments_amount CHECK (amount_inr > 0),
    CONSTRAINT chk_store_seat_payments_status CHECK (status IN ('CREATED', 'SENT', 'PAID', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_store_seat_payments_request
    ON store_seat_payments (request_uuid, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_store_seat_payments_owner
    ON store_seat_payments (owner_user_id, status);

INSERT INTO email_templates (slug, name, subject, html_body, text_body, variables_json, enabled)
VALUES
(
    'store-seat-contact',
    'Store extra seat request',
    'Catalog Studio: extra staff seats for store {{storeNumber}}',
    $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Extra staff seats</h1>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Hi {{name}},</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Admin is reviewing your request for <strong>{{extraSeats}}</strong> extra staff user(s) on store <strong>#{{storeNumber}}</strong> ({{storeName}}).</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">{{message}}</p>
    <p style="margin:0;color:#64748b;font-size:13px;">Reply to this email if you have questions. Store email: {{storeEmail}}</p>
  </div>
</div>
$html$,
    'Hi {{name}}, admin is reviewing extra staff seats for store #{{storeNumber}} {{storeName}}. {{message}}',
    '["name","storeNumber","storeName","storeEmail","extraSeats","message","appName"]'::jsonb,
    TRUE
),
(
    'store-seat-payment',
    'Store extra seat payment link',
    'Pay for extra staff seats on store {{storeNumber}} — link valid 48 hours',
    $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Payment link for extra seats</h1>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Hi {{name}},</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Please pay <strong>₹{{amount}}</strong> to add <strong>{{extraSeats}}</strong> staff user(s) to store <strong>#{{storeNumber}}</strong> ({{storeName}}).</p>
    <p style="margin:0 0 20px;">
      <a href="{{payLink}}" style="display:inline-block;background:#0f766e;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;font-weight:600;">Pay now</a>
    </p>
    <p style="margin:0 0 8px;color:#334155;line-height:1.6;">This payment link expires in 48 hours ({{expiresAt}}).</p>
    <p style="margin:0;color:#64748b;font-size:13px;">After payment, the extra seats are added to your store automatically.</p>
  </div>
</div>
$html$,
    'Pay ₹{{amount}} for {{extraSeats}} extra staff seats on store #{{storeNumber}}. Link (48 hours): {{payLink}}',
    '["name","storeNumber","storeName","extraSeats","amount","payLink","expiresAt","appName"]'::jsonb,
    TRUE
)
ON CONFLICT (slug) DO NOTHING;
