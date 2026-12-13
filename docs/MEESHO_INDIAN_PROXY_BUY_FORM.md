# Meesho India egress — Base-style mini pool (buy form)

**Goal:** Sellers only enter Meesho email/password. Ops keeps a small India exit pool that Meesho/Akamai allows (same idea as Base.com).

**Hard rule:** Do **not** keep or wire an IP until Form D **PASS**. Access Denied = refund/replace, not “try Connect anyway.”

**Already failed (do not buy again as “same product”):**
- Quantic Premium Fraud-0 India (provisioning/ghost checkout issues)
- Proxy-Seller static ISP `43.247.30.128` → Meesho **Access Denied**

---

## Form A — What to buy (Base mini-pool)

| Field | Choose this |
|---|---|
| Product type | **Sticky residential** (preferred) or **mobile India** (Jio/Airtel/Vi) |
| Country | **India** only |
| Session | Sticky as long as offered (30 min–24 h OK for login test) |
| Quantity | Smallest plan (trial / $5 credit / 1 GB) |
| Protocol | HTTP or HTTPS (SOCKS5 OK) |
| Do NOT buy | Datacenter · cheap shared static ISP lottery · unlimited rotating without sticky |

**Refund rule:** Prefer **pay + refund window** over free trial if trial voids refund. Test Meesho login page **within the refund window**.

---

## Form B — Buy order (do in sequence, stop at first PASS)

### Step 0 — Free first (same account you already paid)

1. Open Proxy-Seller support (account: `reathkumar66602@gmail.com`).
2. Ask: **replace** ISP IP `43.247.30.128` — Meesho `supplier.meesho.com` returns Akamai **Access Denied** on that exit.
3. If they give a **new** India IP → run Form D before paying anything else.

Note: Their policy may treat “works as proxy but site WAF blocks” as not refundable. Still ask for replace; if refused, go to Step 1.

### Step 1 — Decodo (ex-Smartproxy) India residential sticky — best first paid try

- Page: https://decodo.com/proxies/list/india  
- Prefer: **smallest paid residential** with **14-day money-back** (avoid free trial if it voids refund).  
- Alt: 3-day / 100 MB trial only if you will cancel before paid convert.  
- Target: **India** + **sticky** session.  
- After credentials → Form D immediately.

### Step 2 — Oxylabs welcome credit (low cash risk)

- New account often gets **~$5 welcome credit** (no/low payment).  
- Spend on **residential or ISP** with India + sticky.  
- https://oxylabs.io/ — check current welcome-credit terms in dashboard.  
- Form D before buying more GB.

### Step 3 — Proxy-Seller **residential** (not another static ISP)

- You already have an account: https://proxy-seller.com/residential-proxies/  
- Buy **smallest residential GB**, country **India**, rotation **sticky** (max sticky / session `-1` if shown).  
- 24 h refund window if they cannot replace a dead proxy — still run Form D in that window.  
- Do **not** buy another cheap static ISP SKU.

### Step 4 — Mobile India (if residential still Access Denied)

- Providers with India mobile (Jio / Airtel / Vi), sticky when possible.  
- Examples to check stock/price: QuanticData India mobile, Decodo mobile, Oxylabs mobile.  
- Higher cost; only after Steps 0–3 fail Meesho page load.

---

## Form C — After you have credentials (paste into chat)

```text
MEESHO POOL CANDIDATE

Provider: _______________
Product: residential sticky / mobile / ISP replace
Country India?: Yes / No
Sticky duration: _______________
Host: _______________
Port: _______________
Username: _______________
Password: _______________
Protocol: http / socks5
Refund window ends: _______________

Full URL:
http://USERNAME:PASSWORD@HOST:PORT
```

Then say: **“test this proxy for Meesho — do not keep if Access Denied”**

Ops will:
1. Temporarily set `MEESHO_BROWSER_PROXY_URL` on the VM  
2. Restart `meesho-browser-worker`  
3. Hit worker login / open supplier.meesho.com through that exit  
4. Report **PASS** or **FAIL** before you leave the refund window  

---

## Form D — Pass / fail (gate before keeping money)

| Check | PASS | FAIL |
|---|---|---|
| Exit geo | India (ipinfo / provider panel) | Not India |
| Open `supplier.meesho.com` via proxy | Login form visible | Title/body **Access Denied** |
| Worker `/v1/login` (test account) | Reaches credential fields / verified | CDN blocked message |
| Marketplaces → Meesho Connect | Badge **live** | **pending live login** |

**PASS** → keep IP; add to mini pool; wire permanently in `.env.gcp`.  
**FAIL** → refund/replace within window; **do not** buy a second of the same SKU blindly.

Long-term (parallel): Meesho partner/OMS API (`docs/MARKETPLACE_OMS_REGISTRATION.md`) so login depends less on proxy reputation.
