"use strict";

const express = require("express");
const { chromium } = require("playwright");

const PORT = Number(process.env.PORT || 8091);
const BASE_URL = (process.env.MEESHO_PANEL_BASE_URL || "https://supplier.meesho.com").replace(/\/+$/, "");
const LOGIN_URLS = [
  `${BASE_URL}/panel/v3/new/login`,
  `${BASE_URL}/login`,
  BASE_URL,
];
const INTERNAL_KEY = process.env.INTERNAL_API_KEY || "";
const NAV_TIMEOUT_MS = Number(process.env.MEESHO_LOGIN_TIMEOUT_MS || 90000);
const RAW_PROXY = (process.env.MEESHO_BROWSER_PROXY_URL || "").trim();
const ALLOW_DIRECT = /^(1|true|yes)$/i.test(process.env.MEESHO_BROWSER_ALLOW_DIRECT || "");
const PLAYWRIGHT_CHANNEL = (process.env.MEESHO_PLAYWRIGHT_CHANNEL || "").trim();
const BIND_HOST = (process.env.MEESHO_WORKER_BIND || "127.0.0.1").trim() || "127.0.0.1";

const app = express();
app.use(express.json({ limit: "256kb" }));

/**
 * Parse proxy URL into Playwright launch options.
 * Supports:
 *   http://host:port
 *   http://user:pass@host:port
 *   socks5://user:pass@host:port
 */
function parseProxy(raw) {
  if (!raw) return null;
  try {
    const u = new URL(raw);
    if (!u.hostname) return null;
    const port = u.port || (u.protocol === "https:" ? "443" : "80");
    const server = `${u.protocol}//${u.hostname}:${port}`;
    const out = { server };
    if (u.username) out.username = decodeURIComponent(u.username);
    if (u.password) out.password = decodeURIComponent(u.password);
    return out;
  } catch {
    // bare host:port → treat as http
    if (/^[\w.-]+:\d+$/.test(raw)) {
      return { server: `http://${raw}` };
    }
    return null;
  }
}

const PROXY = parseProxy(RAW_PROXY);

function requireInternal(req, res, next) {
  if (!INTERNAL_KEY) return next();
  const key = req.header("X-Internal-Api-Key") || "";
  if (key !== INTERNAL_KEY) {
    return res.status(403).json({ ok: false, message: "Worker unauthorized" });
  }
  return next();
}

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    service: "meesho-browser-worker",
    proxyConfigured: Boolean(PROXY),
    allowDirect: ALLOW_DIRECT,
    playwrightChannel: PLAYWRIGHT_CHANNEL || "chromium",
  });
});

app.get("/actuator/health", (_req, res) => {
  res.json({ status: "UP", proxyConfigured: Boolean(PROXY) });
});

/**
 * Base.com-style live Supplier Panel login via Playwright.
 * Traffic exits through MEESHO_BROWSER_PROXY_URL (Indian residential/ISP) when set,
 * so Meesho/Akamai sees an India consumer IP instead of our GCP datacenter IP.
 */
app.post("/v1/login", requireInternal, async (req, res) => {
  const email = String(req.body?.email || "").trim();
  const password = String(req.body?.password || "");
  if (!email || !password) {
    return res.status(400).json({ ok: false, verified: false, message: "email and password are required" });
  }

  if (!PROXY && !ALLOW_DIRECT) {
    return res.status(503).json({
      ok: false,
      verified: false,
      message:
        "Meesho browser login requires MEESHO_BROWSER_PROXY_URL (Indian residential/ISP proxy). " +
        "Without it, Meesho/Akamai blocks Catalog Studio cloud IPs.",
    });
  }

  let browser;
  try {
    browser = await chromium.launch(launchOptions());
    const context = await browser.newContext({
      userAgent:
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
      locale: "en-IN",
      viewport: { width: 1365, height: 900 },
      timezoneId: "Asia/Kolkata",
    });
    const page = await context.newPage();

    let capturedToken = null;
    page.on("response", async (response) => {
      try {
        const url = response.url();
        if (!/login|auth|token|session/i.test(url)) return;
        if (response.status() < 200 || response.status() >= 300) return;
        const ct = response.headers()["content-type"] || "";
        if (!ct.includes("json")) return;
        const json = await response.json().catch(() => null);
        if (!json || typeof json !== "object") return;
        const token =
          json.token ||
          json.accessToken ||
          json.access_token ||
          json?.data?.token ||
          json?.data?.accessToken ||
          json?.data?.access_token ||
          null;
        if (token && typeof token === "string") capturedToken = token;
      } catch {
        // ignore
      }
    });

    let lastError = "Meesho login page did not accept credentials";
    let loggedIn = false;

    for (const loginUrl of LOGIN_URLS) {
      try {
        await page.goto(loginUrl, { waitUntil: "domcontentloaded", timeout: NAV_TIMEOUT_MS });
        await page.waitForTimeout(2000);

        const deniedTitle = ((await page.title().catch(() => "")) || "").toLowerCase();
        const deniedBody = ((await page.locator("body").innerText().catch(() => "")) || "").toLowerCase();
        if (deniedTitle.includes("access denied") || deniedBody.includes("access denied")) {
          return res.status(503).json({
            ok: false,
            verified: false,
            message:
              "Meesho CDN still blocked this exit IP (Access Denied). " +
              "Use a different Indian residential/ISP proxy (not datacenter).",
          });
        }

        const loginTrigger = page.getByRole("link", { name: /^login$/i }).first();
        if (await loginTrigger.isVisible({ timeout: 1500 }).catch(() => false)) {
          await loginTrigger.click().catch(() => {});
          await page.waitForTimeout(1000);
        }

        const emailBox = await findFirstVisible(page, [
          'input[type="email"]',
          'input[name="email"]',
          'input[name="username"]',
          'input[placeholder*="email" i]',
          'input[placeholder*="Email" i]',
          'input[placeholder*="mobile" i]',
          'input[placeholder*="username" i]',
          'input[id*="email" i]',
          'input[id*="user" i]',
        ]);
        const passBox = await findFirstVisible(page, [
          'input[type="password"]',
          'input[name="password"]',
          'input[placeholder*="password" i]',
          'input[id*="password" i]',
        ]);
        if (!emailBox || !passBox) {
          lastError = `Login fields not found at ${loginUrl}`;
          continue;
        }

        await emailBox.fill(email);
        await passBox.fill(password);

        const submit = await findFirstVisible(page, [
          'button[type="submit"]',
          'button:has-text("Log in")',
          'button:has-text("Login")',
          'button:has-text("Sign in")',
          'button:has-text("Continue")',
        ]);
        if (submit) {
          await submit.click();
        } else {
          await passBox.press("Enter");
        }

        await page.waitForTimeout(4000);

        const bodyText = ((await page.locator("body").innerText().catch(() => "")) || "").toLowerCase();
        if (
          bodyText.includes("invalid password") ||
          bodyText.includes("incorrect password") ||
          bodyText.includes("invalid credentials") ||
          bodyText.includes("wrong password")
        ) {
          return res.status(401).json({
            ok: false,
            verified: false,
            message: "Meesho rejected email/password. Check Supplier Panel login.",
          });
        }

        loggedIn = await waitForLoggedIn(page, 25000);
        if (loggedIn) break;
        lastError = `Login did not reach supplier dashboard from ${loginUrl}`;
      } catch (err) {
        lastError = `Login navigation failed: ${err.message || String(err)}`;
      }
    }

    if (!loggedIn) {
      return res.status(502).json({ ok: false, verified: false, message: lastError });
    }

    const cookies = await context.cookies();
    const cookieHeader = cookies.map((c) => `${c.name}=${c.value}`).join("; ");
    const storage = await context.storageState();
    const tokenFromStorage = extractTokenFromStorage(storage) || capturedToken;

    return res.json({
      ok: true,
      verified: true,
      email,
      accessToken: tokenFromStorage || null,
      cookieHeader,
      cookies,
      finalUrl: page.url(),
      message: "Meesho panel login verified via browser session",
    });
  } catch (err) {
    return res.status(500).json({
      ok: false,
      verified: false,
      message: `Meesho browser login failed: ${err.message || String(err)}`,
    });
  } finally {
    if (browser) {
      await browser.close().catch(() => {});
    }
  }
});

async function findFirstVisible(page, selectors) {
  for (const sel of selectors) {
    const loc = page.locator(sel).first();
    if (await loc.isVisible({ timeout: 800 }).catch(() => false)) {
      return loc;
    }
  }
  return null;
}

async function waitForLoggedIn(page, timeoutMs) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    const url = page.url();
    if (/panel|dashboard|orders|inventory|home/i.test(url) && !/login/i.test(url)) {
      return true;
    }
    const text = ((await page.locator("body").innerText().catch(() => "")) || "").toLowerCase();
    if (
      text.includes("pending") ||
      text.includes("orders") ||
      text.includes("inventory") ||
      text.includes("catalog") ||
      text.includes("logout") ||
      text.includes("sign out")
    ) {
      if (!text.includes("sell online to crores") && !text.includes("start selling")) {
        return true;
      }
    }
    await page.waitForTimeout(1000);
  }
  return false;
}

function extractTokenFromStorage(storage) {
  try {
    const origins = storage?.origins || [];
    for (const origin of origins) {
      for (const item of origin.localStorage || []) {
        const val = String(item.value || "");
        if (/^eyJ/.test(val) && val.length > 40) return val;
        try {
          const parsed = JSON.parse(val);
          const token =
            parsed?.token ||
            parsed?.accessToken ||
            parsed?.access_token ||
            parsed?.data?.token ||
            null;
          if (token && typeof token === "string") return token;
        } catch {
          // not json
        }
      }
    }
  } catch {
    // ignore
  }
  return null;
}

app.get("/v1/probe", requireInternal, async (_req, res) => {
  let browser;
  try {
    if (!PROXY && !ALLOW_DIRECT) {
      return res.status(503).json({
        ok: false,
        pass: false,
        message: "No proxy and MEESHO_BROWSER_ALLOW_DIRECT is not set",
      });
    }
    browser = await chromium.launch(launchOptions());
    const context = await browser.newContext({
      userAgent:
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
      locale: "en-IN",
      viewport: { width: 1365, height: 900 },
      timezoneId: "Asia/Kolkata",
    });
    const page = await context.newPage();
    const probeUrl = LOGIN_URLS[0];
    await page.goto(probeUrl, { waitUntil: "domcontentloaded", timeout: NAV_TIMEOUT_MS });
    await page.waitForTimeout(2000);
    const title = ((await page.title().catch(() => "")) || "").trim();
    const body = ((await page.locator("body").innerText().catch(() => "")) || "").trim();
    const denied =
      title.toLowerCase().includes("access denied") || body.toLowerCase().includes("access denied");
    const emailVisible = await page
      .locator('input[type="email"], input[name="email"], input[placeholder*="email" i]')
      .first()
      .isVisible({ timeout: 3000 })
      .catch(() => false);
    return res.json({
      ok: !denied,
      pass: !denied,
      title,
      emailFieldVisible: Boolean(emailVisible),
      finalUrl: page.url(),
      message: denied
        ? "Meesho CDN Access Denied on this exit"
        : "Meesho login page loaded (not Access Denied)",
    });
  } catch (err) {
    return res.status(500).json({
      ok: false,
      pass: false,
      message: `Probe failed: ${err.message || String(err)}`,
    });
  } finally {
    if (browser) {
      await browser.close().catch(() => {});
    }
  }
});

function launchOptions() {
  const opts = {
    headless: true,
    args: ["--disable-blink-features=AutomationControlled", "--no-sandbox"],
  };
  if (PROXY) opts.proxy = PROXY;
  if (PLAYWRIGHT_CHANNEL) opts.channel = PLAYWRIGHT_CHANNEL;
  return opts;
}

app.listen(PORT, BIND_HOST, () => {
  // eslint-disable-next-line no-console
  console.log(
    `meesho-browser-worker listening on ${BIND_HOST}:${PORT} proxy=${
      PROXY ? "configured" : ALLOW_DIRECT ? "direct-home-exit" : "MISSING"
    } channel=${PLAYWRIGHT_CHANNEL || "chromium"}`,
  );
});
