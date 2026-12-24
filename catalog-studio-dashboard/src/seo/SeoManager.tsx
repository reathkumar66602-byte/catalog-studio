import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { canonicalUrl, DEFAULT_OG_IMAGE, seoPageForPath, SITE_NAME } from "./pages";

function upsertMeta(selector: string, attrs: Record<string, string>) {
  let node = document.head.querySelector(selector);
  if (!node) {
    node = document.createElement("meta");
    document.head.appendChild(node);
  }
  for (const [key, value] of Object.entries(attrs)) {
    node.setAttribute(key, value);
  }
}

function upsertLink(rel: string, href: string) {
  let node = document.head.querySelector(`link[rel="${rel}"]`);
  if (!node) {
    node = document.createElement("link");
    node.setAttribute("rel", rel);
    document.head.appendChild(node);
  }
  node.setAttribute("href", href);
}

function upsertJsonLd(id: string, data: unknown) {
  let node = document.getElementById(id);
  if (!node) {
    node = document.createElement("script");
    node.id = id;
    node.setAttribute("type", "application/ld+json");
    document.head.appendChild(node);
  }
  node.textContent = JSON.stringify(data);
}

export function SeoManager() {
  const { pathname } = useLocation();

  useEffect(() => {
    const page = seoPageForPath(pathname);
    const url = canonicalUrl(page.path.startsWith("/") ? page.path : pathname);
    document.title = page.title;
    upsertMeta('meta[name="description"]', { name: "description", content: page.description });
    upsertMeta('meta[name="robots"]', {
      name: "robots",
      content: page.index ? "index,follow" : "noindex,nofollow",
    });
    upsertLink("canonical", url);
    upsertMeta('meta[property="og:title"]', { property: "og:title", content: page.title });
    upsertMeta('meta[property="og:description"]', { property: "og:description", content: page.description });
    upsertMeta('meta[property="og:url"]', { property: "og:url", content: url });
    upsertMeta('meta[property="og:type"]', { property: "og:type", content: "website" });
    upsertMeta('meta[property="og:site_name"]', { property: "og:site_name", content: SITE_NAME });
    upsertMeta('meta[property="og:image"]', { property: "og:image", content: DEFAULT_OG_IMAGE });
    upsertMeta('meta[name="twitter:card"]', { name: "twitter:card", content: "summary" });
    upsertMeta('meta[name="twitter:title"]', { name: "twitter:title", content: page.title });
    upsertMeta('meta[name="twitter:description"]', { name: "twitter:description", content: page.description });

    upsertJsonLd("cs-org-jsonld", {
      "@context": "https://schema.org",
      "@type": "Organization",
      name: SITE_NAME,
      url: "https://www.catalogstudio.in/",
      email: "support@catalogstudio.in",
      logo: "https://www.catalogstudio.in/logo.svg",
    });
    upsertJsonLd("cs-app-jsonld", {
      "@context": "https://schema.org",
      "@type": "SoftwareApplication",
      name: SITE_NAME,
      applicationCategory: "BusinessApplication",
      operatingSystem: "Web",
      url,
      description: page.description,
      offers: { "@type": "Offer", price: "0", priceCurrency: "INR" },
    });
    if (page.faqs?.length) {
      upsertJsonLd("cs-faq-jsonld", {
        "@context": "https://schema.org",
        "@type": "FAQPage",
        mainEntity: page.faqs.map((item) => ({
          "@type": "Question",
          name: item.question,
          acceptedAnswer: { "@type": "Answer", text: item.answer },
        })),
      });
    } else {
      document.getElementById("cs-faq-jsonld")?.remove();
    }
  }, [pathname]);

  return null;
}
