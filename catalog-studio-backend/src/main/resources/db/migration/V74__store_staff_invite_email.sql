INSERT INTO email_templates (slug, name, subject, html_body, text_body, variables_json, enabled)
VALUES
(
    'store-staff-invite',
    'Store staff invite',
    'You were invited to {{storeName}} on Catalog Studio',
    $html$
<div style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;">
  <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:28px;">
    <p style="margin:0 0 8px;color:#0f766e;font-size:12px;letter-spacing:.16em;text-transform:uppercase;">Catalog Studio</p>
    <h1 style="margin:0 0 16px;font-size:22px;color:#0f172a;">Welcome to {{storeName}}</h1>
    <p style="margin:0 0 16px;color:#334155;line-height:1.6;">Hi {{name}}, {{invitedByName}} invited you as <strong>{{roleLabel}}</strong> for store <strong>{{storeName}}</strong>.</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;"><strong>Login email:</strong> {{email}}</p>
    <p style="margin:0 0 12px;color:#334155;line-height:1.6;"><strong>Temporary password:</strong> {{temporaryPassword}}</p>
    <p style="margin:0 0 16px;color:#334155;line-height:1.6;">Please change this password before continuing. Use the button below (or Forgot password on the login page).</p>
    <p style="margin:0 0 20px;">
      <a href="{{resetLink}}" style="display:inline-block;background:#0f766e;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;font-weight:600;">Set a new password</a>
    </p>
    <p style="margin:0;color:#64748b;font-size:13px;">After you change your password you will be asked to sign in. This link expires in {{expiresMinutes}} minutes.</p>
  </div>
</div>
$html$,
    'Hi {{name}}, {{invitedByName}} invited you to {{storeName}} as {{roleLabel}}. Login: {{email}}. Temporary password: {{temporaryPassword}}. Set a new password: {{resetLink}} (expires in {{expiresMinutes}} minutes).',
    '["name","email","storeName","roleLabel","invitedByName","temporaryPassword","resetLink","expiresMinutes","appName"]'::jsonb,
    TRUE
)
ON CONFLICT (slug) DO NOTHING;
