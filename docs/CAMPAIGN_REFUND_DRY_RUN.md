# Campaign reject → refund dry-run (pre-prod)

## Safety

- Do **not** reject paid campaigns on production to “test” refunds.
- Use unit dry-run below (mocked Cashfree) before deploy.
- Optional later: Cashfree **sandbox** order + refund only.

## What must be true on prod after deploy

1. Flyway **V61** applied (`refund_*` columns + `REFUND_PENDING` / `REFUNDED` / `REFUND_FAILED`).
2. Backend includes `CashfreeClient.createRefund` + admin Reject + refund UI.
3. Cashfree app has **refund permission** enabled for the same `CASHFREE_APP_ID` / secret used for PG.
4. Webhook URL still reachable (refund initiation is API-driven; bank settlement is async).

## Automated dry-run

```powershell
. .\scripts\use-jdk21.ps1
cd catalog-studio-backend
mvn -Dtest=PromoCampaignRefundDryRunTest test
```

Expected: all tests **PASS** (no live Cashfree calls).

## Manual checklist (staging / sandbox only)

| Step | Unpaid reject | Paid reject |
| --- | --- | --- |
| Create campaign as seller | ✓ | ✓ |
| Admin approve | ✓ | ✓ |
| Cashfree pay | skip | sandbox pay |
| Admin Reject | ✓ | Reject + refund |
| Payment row | open → CANCELLED | PAID → REFUND_PENDING/REFUNDED |
| Cashfree dashboard | no capture | refund visible on order |
| Seller email / notification | reject notice | refund initiated notice |
| Schedules | n/a or cancelled | PENDING/RUNNING → CANCELLED |

## Pass / fail

- **PASS for unpaid path:** reject works; no Cashfree refund API call.
- **PASS for paid path:** `createRefund` called once with full amount + unique `refund_id`; status not left as PAID; second reject does not double-charge refund.
- **FAIL:** Cashfree 4xx/5xx on refund → payment may stay `REFUND_FAILED` / exception; fix credentials/permissions before prod reject of paid campaigns.

## Pre-prod evidence (2026-05-06)

| Check | Result |
| --- | --- |
| Unit dry-run `PromoCampaignRefundDryRunTest` | **PASS** (mocked; no live PG) |
| Local Flyway **V54–V61** | **PASS** — `promo_campaign_payments.refund_*` present |
| Prod Cashfree refund API auth (nonsense order) | **PASS** — HTTP **404** `order_not_found` (not 401/403) on `POST /orders/{id}/refunds` with live PG keys |
| Prod schema V57+/V61 | **Not applied yet** (prod Flyway tip **V56**; no `promo_campaign_*` tables) |
| Sandbox paid reject | N/A — use **prod-like** dry-run below (same `CASHFREE_*` as VM `.env.gcp`) |
| Prod-like script env load | **PASS** — script reads `catalog-studio-backend/.env` with `CASHFREE_ENV=PROD` |

### Prod-like refund dry-run (same env as platform-api)

Credentials live in `catalog-studio-backend/.env` (mirrored from prod):

```
CASHFREE_ENABLED=true
CASHFREE_ENV=PROD
CASHFREE_APP_ID=...
CASHFREE_SECRET_KEY=...
CASHFREE_API_VERSION=2023-08-01
```

```powershell
# 1) Create ₹1 order (prints payment_session_id)
.\scripts\cashfree-sandbox-refund-dry-run.ps1 -SkipRefund

# 2) Pay that ₹1 in Cashfree checkout, then refund:
.\scripts\cashfree-sandbox-refund-dry-run.ps1 -OrderId PC-DRY...-rf
```

Or one shot after payment is already done:

```powershell
.\scripts\cashfree-sandbox-refund-dry-run.ps1 -OrderId <paid-order-id>
```

Uses `https://api.cashfree.com/pg` when `CASHFREE_ENV=PROD`. Keep amount at ₹1; do not reject unrelated live campaign orders.
