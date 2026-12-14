# Agent handoff — Meesho India pool (Akamai blocker)

**Read this first.** New agents: do not suggest Chrome extension for Meesho OMS. Product decision: email/password only (Base.com-style).

## The blocker (one sentence)

Meesho/Akamai returns **Access Denied** on our worker’s India exit IP. Seller email/password Connect cannot go live until an exit IP loads `supplier.meesho.com` without Access Denied.

## Architecture

```
Dashboard Meesho Connect (email+password)
  → platform-api POST /marketplaces/meesho/panel/connect
  → meesho-browser-worker :8091 POST /v1/login (Playwright)
  → traffic via MEESHO_BROWSER_PROXY_URL (must be India, Meesho-allowed)
  → supplier.meesho.com
```

- VM: GCP `catalog-studio-vm`, env `/opt/catalog-studio/.env.gcp`
- Worker health must show `"proxyConfigured": true` **or** laptop home-exit (`allowDirect: true`)
- **Home-exit (in use):** Tata Play Fiber laptop runs `meesho-browser-worker` + OpenSSH reverse tunnel `VM:18091 → laptop:8091`. Production `MEESHO_BROWSER_WORKER_URL=http://host.docker.internal:18091`. Start: `scripts/start-meesho-home-exit.ps1`. Laptop must stay awake on Tata Fiber.
- Extension OMS cookie sync was **removed** from product UX/API (do not restore as seller path)
- Listing autofill extension is unrelated — keep it

## Already tried (FAILED)

| Provider | Result |
|---|---|
| Quantic Premium Fraud-0 India | Ghost balance / failed provision; user forbade more Quantic balance buys |
| Proxy-Seller static ISP `43.247.30.128` | Egress India OK; Meesho **Access Denied** |
| IPRoyal | No India static ISP stock (earlier check) |

Proxy-Seller account email: `reathkumar66602@gmail.com` (not rahisfashion; `.in` rejected).  
Paddle paid; login reathkumar66602 / pass used for proxy auth `PsMcBTMCoe`; HTTP port **50100**, SOCKS5 **50101**.  
Current wired URL pattern: `http://reathkumar66602:PsMcBTMCoe@43.247.30.128:50100` (burned for Meesho).

Meesho panel creds for Connect **after PASS only**: `rahisfashion2017@gmail.com` / `RAHIdas@2017`.

## Product rules

- No extension for Meesho OMS connect
- No more blind cheap ISP buys
- **PASS** = login page loads via proxy; then wire permanently + Connect
- **FAIL** = Access Denied → refund/replace in window; do not keep

## What to do (Form B order)

Checklist: `docs/MEESHO_INDIAN_PROXY_BUY_FORM.md`

0. Proxy-Seller support: **replace** ISP `43.247.30.128` (Meesho Access Denied) — free first  
1. Decodo India sticky residential (prefer paid + 14-day refund): https://decodo.com/proxies/list/india  
2. Oxylabs ~$5 welcome credit → India sticky  
3. Proxy-Seller **residential** sticky India (not another static ISP)  
4. Mobile India only if 1–3 fail  

When credentials arrive → set `MEESHO_BROWSER_PROXY_URL` on VM → restart worker → Form D pass/fail **inside refund window**.

## Pass / fail gate

| PASS | FAIL |
|---|---|
| `supplier.meesho.com` login form via proxy | Access Denied |
| Connect badge **live** | **pending live login** |

## Code already changed (extension removed from OMS)

- `MeeshoPanelConnectPanel.tsx` — badge `pending live login`
- `MeeshoPanelConnectionService` — no “use Chrome extension”; `acceptExtensionSession` refuses
- Extension content + service-worker — OMS sync UI/handlers removed
- Docs: `MARKETPLACE_OMS_REGISTRATION.md`, `MEESHO_INDIAN_PROXY_BUY_FORM.md`

## Do NOT

- Recommend extension sync for Meesho OMS
- Buy another random $1–3 static ISP hoping
- Burn more Quantic balance
- Soft-connect as “success” without live Meesho page load
