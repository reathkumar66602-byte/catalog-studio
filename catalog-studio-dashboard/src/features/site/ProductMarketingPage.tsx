import { Link } from "react-router-dom";
import { PublicToolShell } from "./MarketingLayout";
import { PublicToolGuide } from "../../seo/PublicToolGuide";
import { seoPageForPath } from "../../seo/pages";

type Props = {
  path: string;
  workspacePath: string;
  bullets: string[];
};

export function ProductMarketingPage({ path, workspacePath, bullets }: Props) {
  const page = seoPageForPath(path);
  const loginTo = `/login?next=${encodeURIComponent(workspacePath)}`;

  return (
    <PublicToolShell>
      <article className="mx-auto max-w-3xl rounded-3xl border border-slate-200 bg-white p-6 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold tracking-tight text-slate-900">{page.h1}</h1>
        <p className="mt-3 text-sm leading-relaxed text-slate-600 md:text-base">{page.description}</p>
        <ul className="mt-5 list-disc space-y-2 pl-5 text-sm leading-relaxed text-slate-600">
          {bullets.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
        <div className="mt-6 flex flex-wrap gap-3">
          <Link to="/register" className="rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800">
            Create account
          </Link>
          <Link to={loginTo} className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-800 hover:bg-slate-50">
            Sign in to open
          </Link>
          <Link to="/contact" className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-800 hover:bg-slate-50">
            Contact support
          </Link>
        </div>
      </article>
      <PublicToolGuide path={path} />
    </PublicToolShell>
  );
}

export function LiveStockMarketingPage() {
  return (
    <ProductMarketingPage
      path="/wholesale-live-stock"
      workspacePath="/live-stock"
      bullets={[
        "Browse live wholesale catalogs from Catalog Studio suppliers.",
        "Book sizes and colors, apply store coupons, and track buyer orders.",
        "Download GST tax invoices after wholesale billing.",
      ]}
    />
  );
}

export function InventoryMarketingPage() {
  return (
    <ProductMarketingPage
      path="/inventory-management"
      workspacePath="/inventory"
      bullets={[
        "Track SKU, size, and color stock in one inventory board.",
        "See on-hand, reserved, and available quantity before you list or dispatch.",
        "Keep Catalog Studio stock aligned with connected marketplace orders.",
      ]}
    />
  );
}

export function BillingMarketingPage() {
  return (
    <ProductMarketingPage
      path="/gst-billing"
      workspacePath="/subscription"
      bullets={[
        "Save GST billing address details for invoices and plan payments.",
        "Download wholesale GST tax invoices from Live Stock orders.",
        "Review subscription payments and transaction history in the seller workspace.",
      ]}
    />
  );
}

export function TrendingMarketingPage() {
  return (
    <ProductMarketingPage
      path="/trending-products"
      workspacePath="/trending"
      bullets={[
        "See trending products on Flipkart, Amazon, and Meesho by category.",
        "Compare price, rating, and listing signals before you source or list.",
        "Use the research inside Catalog Studio after you sign in.",
      ]}
    />
  );
}

export function AiAnalysisMarketingPage() {
  return (
    <ProductMarketingPage
      path="/ai-product-analysis"
      workspacePath="/products/analyze"
      bullets={[
        "Upload product photos and let AI draft titles, attributes, and marketplace fields.",
        "Review every field yourself before you use it on Meesho, Flipkart, or Amazon.",
        "Catalog Studio never submits a marketplace listing without your action.",
      ]}
    />
  );
}
