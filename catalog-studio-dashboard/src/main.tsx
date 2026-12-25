import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { registerSW } from "virtual:pwa-register";
import App from "./App";
import "./index.css";

// Bump when label-PDF crop logic ships so PWA/clients fetch a new hashed bundle.
const CS_LABEL_PDF_BUILD = "2026-12-25-flipkart-amazon-no-qr-v30";
const BUILD_STORAGE_KEY = "cs-label-pdf-build";
const LABEL_RELOAD_GUARD_KEY = "cs-label-pdf-build-reload";

async function clearStaleClientCaches() {
  if ("caches" in window) {
    const keys = await caches.keys();
    await Promise.all(keys.map((key) => caches.delete(key)));
  }
  const regs = await navigator.serviceWorker?.getRegistrations();
  await Promise.all((regs ?? []).map((reg) => reg.unregister()));
}

async function activateLatestBuild(storageKey: string, buildId: string) {
  if (typeof window === "undefined") return false;
  const prev = localStorage.getItem(storageKey);
  localStorage.setItem(storageKey, buildId);
  const staleClient = prev !== buildId && (Boolean(prev) || Boolean(navigator.serviceWorker?.controller));
  if (staleClient) {
    try {
      if (sessionStorage.getItem(LABEL_RELOAD_GUARD_KEY) === buildId) return false;
      sessionStorage.setItem(LABEL_RELOAD_GUARD_KEY, buildId);
    } catch {
      /* ignore */
    }
    try {
      await clearStaleClientCaches();
    } catch {
      /* ignore */
    }
    window.location.reload();
    return true;
  }
  return false;
}

async function activateLatestLabelBuild() {
  if (typeof window === "undefined") return;
  (window as Window & { __CS_LABEL_PDF_BUILD__?: string }).__CS_LABEL_PDF_BUILD__ = CS_LABEL_PDF_BUILD;
  await activateLatestBuild(BUILD_STORAGE_KEY, CS_LABEL_PDF_BUILD);
}

void activateLatestLabelBuild();

registerSW({
  immediate: true,
  onNeedRefresh() {
    window.location.reload();
  },
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
