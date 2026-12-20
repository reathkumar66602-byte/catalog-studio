import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { registerSW } from "virtual:pwa-register";
import App from "./App";
import "./index.css";

// Bump when label-PDF crop logic ships so PWA/clients fetch a new hashed bundle.
const CS_LABEL_PDF_BUILD = "2026-12-19-flipkart-guard-v29";
const BUILD_STORAGE_KEY = "cs-label-pdf-build";

async function activateLatestLabelBuild() {
  if (typeof window === "undefined") return;
  (window as Window & { __CS_LABEL_PDF_BUILD__?: string }).__CS_LABEL_PDF_BUILD__ = CS_LABEL_PDF_BUILD;
  const prev = localStorage.getItem(BUILD_STORAGE_KEY);
  localStorage.setItem(BUILD_STORAGE_KEY, CS_LABEL_PDF_BUILD);
  // One-time hard refresh when a new label-PDF build ships (kills stale PWA precache).
  if (prev && prev !== CS_LABEL_PDF_BUILD) {
    try {
      if ("caches" in window) {
        const keys = await caches.keys();
        await Promise.all(keys.map((key) => caches.delete(key)));
      }
      const regs = await navigator.serviceWorker?.getRegistrations();
      await Promise.all((regs ?? []).map((reg) => reg.unregister()));
    } catch {
      /* ignore */
    }
    window.location.reload();
  }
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
