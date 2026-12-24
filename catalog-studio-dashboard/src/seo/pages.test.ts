import { describe, expect, it } from "vitest";
import { PUBLIC_SEO_PAGES, seoPageForPath } from "./pages";

describe("PUBLIC_SEO_PAGES", () => {
  it("gives every public page a unique title and path", () => {
    const paths = PUBLIC_SEO_PAGES.map((page) => page.path);
    const titles = PUBLIC_SEO_PAGES.map((page) => page.title);
    expect(new Set(paths).size).toBe(paths.length);
    expect(new Set(titles).size).toBe(titles.length);
  });

  it("indexes public tool pages and hides the workspace", () => {
    expect(seoPageForPath("/calculator").index).toBe(true);
    expect(seoPageForPath("/meesho-shipping-label-crop").title).toMatch(/Meesho shipping label crop/i);
    expect(seoPageForPath("/wholesale-live-stock").index).toBe(true);
    expect(seoPageForPath("/inventory-management").index).toBe(true);
    expect(seoPageForPath("/gst-billing").index).toBe(true);
    expect(seoPageForPath("/trending-products").index).toBe(true);
    expect(seoPageForPath("/ai-product-analysis").index).toBe(true);
    expect(seoPageForPath("/contact").index).toBe(true);
    expect(seoPageForPath("/dashboard").index).toBe(false);
    expect(seoPageForPath("/login").index).toBe(false);
    expect(seoPageForPath("/inventory").index).toBe(false);
    expect(seoPageForPath("/live-stock").index).toBe(false);
  });
});
