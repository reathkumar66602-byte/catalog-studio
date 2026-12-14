# CatalogStudio Enterprise Campaign & Advertisement Management

## 1. Architecture decision

**Reuse and extend the existing seller-funded `promocampaign` module inside platform-api** (`catalog-studio-backend`). Do **not** create a parallel campaigns system.

| Option | Decision |
| --- | --- |
| Independent `campaign-service` now | **Deferred (stage 2)** — extract after queue-backed workers + recipient ledger prove stable |
| Keep in platform-api | **Yes for stage 1** — reuses Cashfree webhook, Meta/MSG91/Zepto adapters, JWT, Flyway |
| Duplicate admin lifecycle campaigns | **No** — `com.catalogstudio.campaign` stays admin subscription lifecycle only |

Rationale: supplier/support already show the strangler pattern; campaign APIs, payments, and outbound providers are already wired in platform. Stage 1 hardens scale (paged audience, recipient + delivery logs, configurable pricing, interests/consent). Stage 2 extracts `services/campaign-service` with its own DB + RabbitMQ workers when multi-replica dispatch needs isolation.

## 2. Existing features reused

- `promo_campaign_requests/payments/schedules/rate_cards/images/status_events`
- Cashfree PG client + signed webhook (`PC-*` orders) + idempotent `payment_webhook_events`
- `WhatsAppOutboundService` (Meta), `SmsOutboundService` (MSG91), `MailDispatchService` (Zepto/SMTP)
- `PromoCampaignChannelStatus` (never mark channel READY when provider unavailable)
- Billing GST via `BillingSettings` (overridable by campaign pricing settings)
- Business location (`businesses.city/state/country`) for geo filters
- Dashboard seller + admin promo UI routes

## 3. New features implemented (stage 1)

### Database — Flyway `V60__enterprise_campaign_management.sql`
- `interest_categories` + seed taxonomy (14 parents + subcategories)
- `user_interests` / `user_interest_history`
- `marketing_consents` (EMAIL / WHATSAPP / SMS)
- `promo_campaign_pricing_settings` (profit %, platform fee %, GST override, minimum, currency)
- Campaign content/targeting columns on `promo_campaign_requests`
- Audience bands: `500`, `1000000`, `CUSTOM` (+ existing)
- Kinds: `SPECIAL_OFFER`, `PRODUCT_PROMOTION`, `STORE_PROMOTION`, `GENERAL_ANNOUNCEMENT`, `FESTIVAL_SEASONAL`
- Statuses: `CHANGES_REQUESTED`, `PAUSED`, `FAILED`
- `promo_campaign_recipients` (wave snapshot)
- `promo_campaign_delivery_logs` (per-channel, idempotency key)
- `promo_campaign_reviews`
- `user_notifications`

### Backend APIs
| Endpoint | Purpose |
| --- | --- |
| `GET /api/v1/interests` | Interest taxonomy tree |
| `GET/PUT /api/v1/me/interests` | Profile interests |
| `GET/PUT /api/v1/me/marketing-consents` | Channel opt-in/out |
| `GET /api/v1/me/notifications` | In-app campaign notifications |
| `POST /api/v1/promo-campaigns/audience/preview` | Eligible / unique audience estimate |
| `GET /api/v1/promo-campaigns/analytics` | Seller campaign analytics |
| `GET /api/v1/admin/promo-campaigns/analytics` | Admin overview |
| `POST /api/v1/admin/promo-campaigns/{id}/request-changes` | Admin review loop |

### Pricing formula (configurable, not hard-coded)
1. Provider cost (rate cards)  
2. Profit = cost × profit% (default **10%**)  
3. Platform fee = (cost + profit) × fee% (default **1%**)  
4. GST on taxable (default from billing settings / **18%**)  
5. Payable = max(taxable + GST, minimum charge)

### Audience engine
- Account types, interests (OR/AND), registration range/sort, states/cities/countries
- Consent: explicit `OPTED_OUT` excluded; missing consent currently allowed (document for compliance hardening)
- Paged resolution — **no `findAll()` into memory**
- Unique users; recipient cap from band / custom limit

### Dispatch
- Still `@Scheduled` wave job (stage 1)
- Streams audience in pages of 500
- Persists `promo_campaign_recipients` + `promo_campaign_delivery_logs`
- Idempotency key `scheduleId:userId:channel`
- Channel failures are independent (partial recipient status)

### Frontend
- Campaign create wizard: multi-channel, targeting, preview, quote breakdown
- Draft → upload images → submit (fixes image-required create bug)
- **History** `/promo-campaigns/history`, **Invoices** `/promo-campaigns/payments`, **Analytics** `/promo-campaigns/analytics`
- Admin: request changes + `CHANGES_REQUESTED` filter
- Settings → **Shopping interests** + marketing consent (`/settings/shopping-interests`)

## 4. Refunds (reject / cancel after pay)

When admin **rejects** (or seller **cancels**) a campaign that already paid via Cashfree:

1. Open schedules are cancelled.
2. Unpaid checkout sessions are cancelled.
3. The **PAID** Cashfree order is refunded via `POST /orders/{order_id}/refunds` back to the **original payment method**.
4. Payment status → `REFUND_PENDING` / `REFUNDED` (Flyway **V61**).
5. Seller is emailed and notified in-app.

Reject before payment only cancels open checkouts (nothing to refund).

## 5. Remaining backlog

| Item | Status |
| --- | --- |
| Extract `campaign-service` + own Postgres DB | Stage 2 |
| RabbitMQ wave-batch consumer | **Done** when `MESSAGING_ENABLED=true` — due waves enqueue batches; listener sends; falls back to in-process if messaging off |
| Campaign invoice HTML | **Done** — `/promo-campaigns/payments` + `/{id}/invoice` |
| Delivery provider webhooks (WA/SMS delivery receipts) | Pending |
| 1L / 10L load performance test report | Pending |
| Dedicated Customers/Retailers/Wholesalers roles | Proxied via existing USER/SELLER |
| Wishlist / search-history interest inference | Not in schema yet |
| SMS go-live | Live — TrueConnect CONTENT/LINK/OTP TE ids + MSG91 DLT v2 |
| Local JDK | Use `scripts/use-jdk21.ps1` (JDK 21 at `D:\software\jdk-21-tmp\...`) |

## 6. Deployment / rollback

### Deploy
1. Ensure platform uses **Java 21** (local default JDK 8 cannot compile this repo).
2. Deploy platform-api so Flyway runs **V60**.
3. Restart backend with existing WA/SMS/mail env:
   - `CATALOGSTUDIO_WHATSAPP_SEND_ENABLED=true` + Meta token/phone/template
   - `CATALOGSTUDIO_SMS_SEND_ENABLED` only after MSG91 DLT ready
   - Zepto/SMTP for email
4. Deploy dashboard with Campaigns + Shopping interests routes.

### Rollback
1. Revert dashboard + platform-api images.
2. Do **not** drop V60 tables in production without backup; schema is additive.
3. If needed, disable dispatch with `SEND_ENABLED=false` flags without schema rollback.

## 7. Pending provider configuration

- **WhatsApp (Meta):** token + `catalog_studio_promo` APPROVED; SEND enabled in prior work.
- **SMS (MSG91 DLT v2):** PE `1201179605605533525`, header `CTLGST`, TE ids CONTENT `…15212` / LINK `…76627` / OTP `…54970`.
- **Email (Zepto):** already preferred for campaigns when token present.
- **Cashfree:** existing subscription/promo checkout; no refund API yet.

## 8. Security notes

- Admin APIs require `ROLE_ADMIN`.
- Audience preview does not expose contact PII — counts only.
- Delivery logs store email/mobile snapshots for audit of sends already authorized.
- Opt-out respected per channel when `OPTED_OUT` is set.
- Webhooks remain signature-verified; frontend payment success is never trusted alone.
