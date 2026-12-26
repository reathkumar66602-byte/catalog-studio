import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { VitePWA } from "vite-plugin-pwa";
import { labelDownloadPlugin } from "./vite.label-download";
import { seoPrerenderPlugin } from "./vite.seo-prerender";

export default defineConfig({
  plugins: [
    labelDownloadPlugin(),
    react(),
    tailwindcss(),
    VitePWA({
      registerType: "autoUpdate",
      includeAssets: ["favicon.svg", "apple-touch-icon.png", "logo.png", "logo.svg", "push-sw.js"],
      manifest: {
        id: "/",
        name: "Catalog Studio",
        short_name: "Catalog Studio",
        description: "AI marketplace listings, labels, and tools for Meesho and Flipkart sellers",
        theme_color: "#0F766E",
        background_color: "#0F766E",
        display: "standalone",
        orientation: "any",
        start_url: "/",
        scope: "/",
        lang: "en",
        categories: ["business", "productivity"],
        icons: [
          {
            src: "pwa-192.png",
            sizes: "192x192",
            type: "image/png",
          },
          {
            src: "pwa-512.png",
            sizes: "512x512",
            type: "image/png",
          },
          {
            src: "pwa-512.png",
            sizes: "512x512",
            type: "image/png",
            purpose: "maskable",
          },
        ],
      },
      workbox: {
        importScripts: ["/push-sw.js"],
        cleanupOutdatedCaches: true,
        clientsClaim: true,
        skipWaiting: true,
        navigateFallback: "/index.html",
        // Never serve the SPA shell for API/file URLs (bill PDFs, uploads, etc.).
        navigateFallbackDenylist: [/^\/api\//, /^\/swagger-ui/, /^\/v3\/api-docs/, /^\/robots\.txt$/, /^\/sitemap\.xml$/],
        globPatterns: ["**/*.{js,css,html,ico,png,svg,jpg,jpeg,webp,woff2,txt,xml}"],
        // Dashboard + pdfjs bundle exceeds workbox default 2 MiB; raise so vite build can ship.
        maximumFileSizeToCacheInBytes: 4 * 1024 * 1024,
        runtimeCaching: [
          {
            urlPattern: ({ url }) => url.pathname.startsWith("/api/"),
            handler: "NetworkOnly",
          },
          {
            urlPattern: ({ request }) => request.mode === "navigate",
            handler: "NetworkFirst",
            options: {
              cacheName: "cs-pages",
              networkTimeoutSeconds: 3,
            },
          },
        ],
      },
      devOptions: {
        enabled: false,
      },
    }),
    seoPrerenderPlugin(),
  ],
  server: {
    port: 5173,
    proxy: {
      "/api/v1/labels": "http://localhost:8092",
      "/api": "http://localhost:8080",
      "/swagger-ui": "http://localhost:8080",
      "/v3/api-docs": "http://localhost:8080",
    },
  },
  optimizeDeps: {
    include: ["pdfjs-dist"],
  },
  test: {
    environment: "jsdom",
  },
});
