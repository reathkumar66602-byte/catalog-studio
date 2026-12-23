-- Extra store users are quoted by admin after a store-owner request.
-- Payment success is recorded here; seats are applied only after admin confirmation.

ALTER TABLE store_seat_payments
    ADD COLUMN IF NOT EXISTS mail_description VARCHAR(2000);

ALTER TABLE store_seat_payments
    ADD COLUMN IF NOT EXISTS recipient_emails TEXT;

ALTER TABLE store_seat_payments
    ADD COLUMN IF NOT EXISTS expiry_hours INT;

UPDATE email_templates
SET
    subject = 'Pay for extra staff seats on store {{storeNumber}}',
    html_body = $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Payment link for extra seats</h1>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Hi {{name}},</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">{{message}}</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Please pay <strong>₹{{amount}}</strong> (GST included) to add <strong>{{extraSeats}}</strong> staff user(s) to store <strong>#{{storeNumber}}</strong> ({{storeName}}).</p>
    <p style="margin:0 0 20px;">
      <a href="{{payLink}}" style="display:inline-block;background:#0f766e;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;font-weight:600;">Pay now</a>
    </p>
    <p style="margin:0 0 8px;color:#334155;line-height:1.6;">This payment link expires at {{expiresAt}}.</p>
    <p style="margin:0;color:#64748b;font-size:13px;">The store owner must sign in to Catalog Studio to complete payment. After payment, admin will add the extra users to the store.</p>
  </div>
</div>
$html$,
    text_body = 'Pay ₹{{amount}} for {{extraSeats}} extra staff seats on store #{{storeNumber}}. {{message}} Link expires {{expiresAt}}: {{payLink}}',
    variables_json = '["name","storeNumber","storeName","extraSeats","amount","payLink","expiresAt","message","appName"]'::jsonb
WHERE slug = 'store-seat-payment';

INSERT INTO email_templates (slug, name, subject, html_body, text_body, variables_json, enabled)
VALUES
(
    'store-seat-granted',
    'Store extra seats granted',
    'Extra staff seats are now available on store {{storeNumber}}',
    $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Extra staff seats added</h1>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Hi {{name}},</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;">Admin added <strong>{{extraSeats}}</strong> extra staff user(s) to store <strong>#{{storeNumber}}</strong> ({{storeName}}). You can invite them from Store team.</p>
    <p style="margin:0;color:#64748b;font-size:13px;">Staff limit is now {{staffSeatLimit}}. The store owner is not counted.</p>
  </div>
</div>
$html$,
    'Admin added {{extraSeats}} extra staff seats to store #{{storeNumber}}. Staff limit is now {{staffSeatLimit}}.',
    '["name","storeNumber","storeName","extraSeats","staffSeatLimit","appName"]'::jsonb,
    TRUE
)
ON CONFLICT (slug) DO NOTHING;
