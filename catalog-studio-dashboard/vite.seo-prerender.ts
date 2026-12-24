import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import type { Plugin } from "vite";
import {
  canonicalUrl,
  DEFAULT_OG_IMAGE,
  escapeHtml,
  PUBLIC_SEO_PAGES,
  SITE_NAME,
  type SeoPage,
} from "./src/seo/pages";

function stripExistingSeo(html: string) {
  return html
    .replace(/<meta\s+name="robots"[^>]*>\s*/gi, "")
    .replace(/<link\s+rel="canonical"[^>]*>\s*/gi, "")
    .replace(/<meta\s+property="og:[^"]+"[\s\S]*?>\s*/gi, "")
    .replace(/<meta\s+name="twitter:[^"]+"[^>]*>\s*/gi, "")
    .replace(/<script type="application\/ld\+json">[\s\S]*?<\/script>\s*/gi, "")
    .replace(/<noscript>[\s\S]*?<\/noscript>/gi, "");
}

function upsertHead(html: string, page: SeoPage) {
  const url = canonicalUrl(page.path);
  const robots = page.index ? "index,follow" : "noindex,nofollow";
  let next = stripExistingSeo(html).replace(/<title>[\s\S]*?<\/title>/, `<title>${escapeHtml(page.title)}</title>`);
  next = next.replace(
    /<meta\s+name="description"\s+content="[^"]*"\s*\/?>/,
    `<meta name="description" content="${escapeHtml(page.description)}" />`,
  );

  const extra = [
    `<meta name="robots" content="${robots}" />`,
    `<link rel="canonical" href="${url}" />`,
    `<meta property="og:title" content="${escapeHtml(page.title)}" />`,
    `<meta property="og:description" content="${escapeHtml(page.description)}" />`,
    `<meta property="og:url" content="${url}" />`,
    `<meta property="og:type" content="website" />`,
    `<meta property="og:site_name" content="${SITE_NAME}" />`,
    `<meta property="og:image" content="${DEFAULT_OG_IMAGE}" />`,
    `<meta name="twitter:card" content="summary" />`,
    `<meta name="twitter:title" content="${escapeHtml(page.title)}" />`,
    `<meta name="twitter:description" content="${escapeHtml(page.description)}" />`,
    `<script type="application/ld+json">${JSON.stringify({
      "@context": "https://schema.org",
      "@type": "SoftwareApplication",
      name: SITE_NAME,
      applicationCategory: "BusinessApplication",
      operatingSystem: "Web",
      url,
      description: page.description,
    })}</script>`,
  ];
  if (page.faqs?.length) {
    extra.push(
      `<script type="application/ld+json">${JSON.stringify({
        "@context": "https://schema.org",
        "@type": "FAQPage",
        mainEntity: page.faqs.map((item) => ({
          "@type": "Question",
          name: item.question,
          acceptedAnswer: { "@type": "Answer", text: item.answer },
        })),
      })}</script>`,
    );
  }

  next = next.replace("</head>", `    ${extra.join("\n    ")}\n  </head>`);

  const noscript = [
    `<noscript>`,
    `<main>`,
    `<h1>${escapeHtml(page.h1)}</h1>`,
    `<p>${escapeHtml(page.description)}</p>`,
    ...(page.howTo ?? []).map((step) => `<p>${escapeHtml(step)}</p>`),
    `</main>`,
    `</noscript>`,
  ].join("");
  if (next.includes('<div id="root"></div>')) {
    next = next.replace('<div id="root"></div>', `<div id="root"></div>${noscript}`);
  }
  return next;
}

export function seoPrerenderPlugin(): Plugin {
  return {
    name: "catalog-studio-seo-prerender",
    apply: "build",
    closeBundle() {
      const dist = resolve(process.cwd(), "dist");
      const shell = readFileSync(resolve(dist, "index.html"), "utf8");
      for (const page of PUBLIC_SEO_PAGES) {
        const html = upsertHead(shell, page);
        if (page.path === "/") {
          writeFileSync(resolve(dist, "index.html"), html);
          continue;
        }
        const file = resolve(dist, `.${page.path}`, "index.html");
        mkdirSync(dirname(file), { recursive: true });
        writeFileSync(file, html);
      }
    },
  };
}
