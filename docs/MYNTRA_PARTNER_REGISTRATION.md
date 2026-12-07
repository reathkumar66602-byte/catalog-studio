# Myntra partner registration track (Catalog Studio OMS)

**Status:** Registration track started — API client not live until Myntra issues credentials.  
**Goal:** Multi-seller OMS (inventory, orders, labels) for Indian retailers on Myntra PPMP, same product shape as Flipkart / Amazon / Meesho.

---

## Important difference vs Amazon / Flipkart

| | Amazon / Flipkart | Myntra |
|--|-------------------|--------|
| Open partner signup | Yes (SPP / Partner portal) | **No** open self-serve OMS developer signup |
| Credentials | LWA / App ID+Secret after form | **Merchant ID + Secret Key** issued by Myntra after a ticket |
| Typical model | OAuth or app credentials | Static shared secret + warehouse / store codes |
| Docs | Public SP-API / FMSAPI | MMIP dashboard + workflow docs (`mmip.myntrainfo.com`) |

Catalog Studio will store **per-seller** Myntra merchant credentials once issued (Base.com-style), not one global key forever.

---

## What Catalog Studio already scaffolded

| Item | Location |
|------|----------|
| Channel enum | `OmsChannel.MYNTRA` |
| Env / config | `MYNTRA_*` in `.env.example`, `application.yml`, `docker-compose.gcp.yml` |
| Platform status chip | Marketplaces → Platform OMS includes MYNTRA |
| Listing sync | Rejects with clear message until credentials live |

```env
MYNTRA_OMS_ENABLED=false
MYNTRA_MERCHANT_ID=
MYNTRA_SECRET_KEY=
MYNTRA_WAREHOUSE_ID=
MYNTRA_API_BASE_URL=https://apis.myntra.com
```

---

## Human steps (you / seller + Myntra)

### A) For Catalog Studio as multi-seller OMS partner

1. Confirm at least one **active Myntra seller** on **PPMP** (pure play marketplace) who will pilot Catalog Studio.  
2. Open [MMIP](https://mmip.myntrainfo.com/) / seller panel and raise an **OMS migration / integration** ticket (or ask the brand’s Myntra account manager).  
3. State clearly:
   - OMS name: **Catalog Studio**  
   - Website: https://www.catalogstudio.in  
   - Contact: support@catalogstudio.in / +91 9560111849  
   - Model: **PPMP** inventory + orders + returns  
   - Multi-seller SaaS (each seller gets their own merchant credentials)  
4. Ask Myntra to issue for the pilot seller:
   - Merchant ID  
   - Secret Key  
   - Warehouse ID(s) / store codes  
   - Base API host / auth header scheme (often only in MMIP private docs)  
5. After credentials arrive, paste into production `.env.gcp` (or per-seller UI once connect flow ships) and set `MYNTRA_OMS_ENABLED=true`.  
6. Run a **single-SKU inventory push** + **test order** with Myntra before enabling for all sellers.

### B) Suggested ticket email

```text
Subject: OMS integration request — Catalog Studio (PPMP)

Hello Myntra Partner / Integration team,

We operate Catalog Studio (https://www.catalogstudio.in), a multi-channel OMS for Indian sellers
(Amazon SP-API, Flipkart Partner API, Meesho panel, and now Myntra PPMP).

Please enable PPMP API access for OMS integration:

- Company: Catalog Studio (Shritaji)
- Contact: support@catalogstudio.in | +91 9560111849
- Pilot seller: <seller legal name / Seller ID>
- Required: Merchant ID, Secret Key, Warehouse ID(s), v4 API auth details
- Scope: inventory push, order create/update, RTD, invoice/label download, returns

We will complete a single-SKU inventory sync and test order before go-live.

Thank you,
Catalog Studio
```

### C) Portals

- MMIP home: https://mmip.myntrainfo.com/  
- MMIP documentation (workflows): https://mmip.myntrainfo.com/documentation  
- Public API landing (limited): https://apidocs.myntra.com/

---

## After credentials (engineering next)

1. Implement `MyntraApiClient` (auth + inventory + orders) using MMIP private API reference.  
2. Per-seller connect UI (merchant id / secret / warehouse), encrypted like Amazon/Meesho.  
3. Wire `PlatformOmsService` / `ListingSyncService` MYNTRA branches to live client.  
4. QA: inventory absolute qty rules, multi-line v4 orders, packet-id labels.

---

## Checklist

- [ ] Pilot Myntra PPMP seller identified (registering Shritaji / Catalog Studio on Partner Portal)  
- [x] Ticket text prepared (`docs/MYNTRA_OMS_TICKET_PASTE.txt`) + copy emailed to `support@catalogstudio.in`  
- [x] Onboarding / OMS emails sent to `partners@myntra.com`, `vendor.onboarding@myntra.com`, `MyntraRisingStars@myntra.com`  
- [x] Partner Portal account **created** + logged in (`support@catalogstudio.in`)  
- [x] Myntra confirmation email received: login and fill **brand + warehouse** details  
- [x] Seller Information draft: GSTIN `19CMZPM0096H1ZA` verified, signature + Axis cheque uploaded, bank penny-drop **requested**  
- [ ] **Blocked:** Axis bank penny-drop amount not received — portal will not unlock Warehouse/Brand until Seller Information → Next succeeds  
- [ ] After bank verify: Warehouse → Brand → submit onboarding  
- [ ] Raise OMS migration / Integration ticket → paste ticket text → record ticket number  
- [ ] Merchant ID + Secret + Warehouse received  
- [ ] Auth scheme documented from MMIP  
- [ ] Secrets in `.env.gcp` (or per-seller DB)  
- [ ] `MYNTRA_OMS_ENABLED=true` after test SKU + test order  
- [ ] Live client + UI connect shipped  
