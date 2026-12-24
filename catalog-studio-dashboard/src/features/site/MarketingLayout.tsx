import { Link, Outlet, useLocation } from "react-router-dom";
import { useEffect, useState, type ReactNode } from "react";
import { Mail, Menu, X } from "lucide-react";
import { useAuth } from "../../store/auth";
import { useSite } from "./useSite";
import { useI18n } from "../../i18n/LanguageProvider";
import { LanguageSelect } from "../../i18n/LanguageSelect";
import { ParentCompanyMark } from "../../components/ParentCompanyMark";

export function MarketingLayout() {
  const site = useSite();
  const { user } = useAuth();
  const { t } = useI18n();
  const location = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);
  const name = site.branding.siteName;
  const logo = site.branding.logoUrl || "/logo.svg";

  useEffect(() => {
    setMobileOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!mobileOpen) return;
    const previous = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previous;
    };
  }, [mobileOpen]);

  return (
    <div className="min-h-dvh overflow-x-clip bg-white text-slate-900">
      <header className="sticky top-0 z-30 border-b border-slate-100 bg-white pt-[env(safe-area-inset-top)]">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-2 px-3 py-3 sm:gap-4 sm:px-4">
          <Link to="/" className="flex min-w-0 flex-col gap-0.5">
            <span className="flex min-w-0 items-center gap-2 text-base font-semibold text-sky-800 sm:text-lg">
              <img src={logo} alt="" className="h-8 w-8 shrink-0 rounded-xl sm:h-9 sm:w-9" />
              <span className="truncate">{name}</span>
            </span>
            <ParentCompanyMark variant="inline" className="hidden pl-10 sm:flex" />
          </Link>
          <div className="flex shrink-0 items-center gap-1.5 sm:gap-3">
            <LanguageSelect compact />
            <nav className="hidden items-center gap-2 sm:flex sm:gap-3">
              <Link to="/meesho-shipping-label-crop" className="px-2 py-1.5 text-sm font-medium text-slate-700 hover:text-sky-800">
                Label crop
              </Link>
              <Link to="/calculator" className="px-2 py-1.5 text-sm font-medium text-slate-700 hover:text-sky-800">
                Calculator
              </Link>
              <Link to="/contact" className="px-2 py-1.5 text-sm font-medium text-slate-700 hover:text-sky-800">
                {t("marketing.contact")}
              </Link>
              {user && (
                <Link to="/dashboard" className="rounded-lg px-3 py-1.5 text-sm font-semibold text-teal-800 hover:bg-teal-50">
                  {t("marketing.workspace")}
                </Link>
              )}
              <Link to="/login" className="rounded-lg px-3 py-1.5 text-sm font-semibold text-slate-800 hover:bg-slate-50">
                {t("login.submit")}
              </Link>
              <Link to="/register" className="rounded-lg bg-teal-700 px-3 py-1.5 text-sm font-semibold text-white hover:bg-teal-800">
                {t("register.submit")}
              </Link>
            </nav>
            <button
              type="button"
              className="rounded-lg p-2 text-slate-700 hover:bg-slate-100 sm:hidden"
              aria-label={mobileOpen ? "Close menu" : "Open menu"}
              aria-expanded={mobileOpen}
              onClick={() => setMobileOpen((value) => !value)}
            >
              {mobileOpen ? <X size={20} /> : <Menu size={20} />}
            </button>
          </div>
        </div>
      </header>

      {mobileOpen && (
        <div className="fixed inset-0 z-40 sm:hidden" role="dialog" aria-modal="true" aria-label="Site menu">
          <button
            type="button"
            className="absolute inset-0 bg-slate-950/40"
            aria-label="Close menu"
            onClick={() => setMobileOpen(false)}
          />
          <div className="absolute inset-x-0 top-[calc(env(safe-area-inset-top)+3.75rem)] mx-3 rounded-2xl border border-slate-200 bg-white p-3 shadow-xl">
            <nav className="flex flex-col gap-1">
              <Link to="/meesho-shipping-label-crop" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Meesho label crop
              </Link>
              <Link to="/shipping-label-crop" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Flipkart label crop
              </Link>
              <Link to="/calculator" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Profit calculator
              </Link>
              <Link to="/wholesale-live-stock" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Wholesale live stock
              </Link>
              <Link to="/inventory-management" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Inventory management
              </Link>
              <Link to="/gst-billing" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                GST billing
              </Link>
              <Link to="/trending-products" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Trending products
              </Link>
              <Link to="/ai-product-analysis" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                AI product analysis
              </Link>
              <Link to="/contact" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                {t("marketing.contact")}
              </Link>
              {user && (
                <Link to="/dashboard" className="rounded-xl px-3 py-3 text-sm font-semibold text-teal-800 hover:bg-teal-50">
                  {t("marketing.workspace")}
                </Link>
              )}
              <Link to="/privacy" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                {t("marketing.privacy")}
              </Link>
              <Link to="/terms" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Terms
              </Link>
              <Link to="/grievance" className="rounded-xl px-3 py-3 text-sm font-medium text-slate-800 hover:bg-slate-50">
                Grievance
              </Link>
              <Link to="/login" className="rounded-xl px-3 py-3 text-sm font-semibold text-slate-800 hover:bg-slate-50">
                {t("login.submit")}
              </Link>
              <Link to="/register" className="rounded-xl bg-teal-700 px-3 py-3 text-center text-sm font-semibold text-white hover:bg-teal-800">
                {t("register.submit")}
              </Link>
            </nav>
          </div>
        </div>
      )}

      <Outlet />
      <footer className="border-t border-slate-800 bg-[#07111f] text-slate-300 pb-[env(safe-area-inset-bottom)]">
        <div className="mx-auto max-w-6xl px-4 py-14">
          <div className="grid gap-10 md:grid-cols-2 lg:grid-cols-12">
            <div className="lg:col-span-4">
              <Link to="/" className="inline-flex items-center gap-2.5 text-lg font-semibold text-white">
                <img src={logo} alt="" className="h-9 w-9 shrink-0 rounded-xl" />
                <span>{name}</span>
              </Link>
              <p className="mt-3 max-w-sm text-sm leading-relaxed text-slate-400">{t("land.footer")}</p>
              <div className="mt-4 inline-flex items-center gap-2 rounded-full border border-white/10 bg-white/[0.04] px-3 py-1.5 text-xs text-slate-300">
                <span className="h-2 w-2 rounded-full bg-teal-400" />
                <span>
                  A <strong className="font-semibold text-white">Shritaji</strong> Company
                </span>
              </div>
            </div>

            <div className="text-sm lg:col-span-2">
              <p className="text-xs font-semibold uppercase tracking-[0.16em] text-slate-400">Platform</p>
              <div className="mt-4 flex flex-col gap-2.5">
                <Link to="/meesho-shipping-label-crop" className="text-slate-300 transition hover:text-teal-300">
                  Meesho label crop
                </Link>
                <Link to="/shipping-label-crop" className="text-slate-300 transition hover:text-teal-300">
                  Flipkart label crop
                </Link>
                <Link to="/calculator" className="text-slate-300 transition hover:text-teal-300">
                  Profit calculator
                </Link>
                <Link to="/chrome-extension" className="text-slate-300 transition hover:text-teal-300">
                  Chrome extension
                </Link>
                <Link to="/wholesale-live-stock" className="text-slate-300 transition hover:text-teal-300">
                  Wholesale live stock
                </Link>
                <Link to="/inventory-management" className="text-slate-300 transition hover:text-teal-300">
                  Inventory management
                </Link>
                <Link to="/gst-billing" className="text-slate-300 transition hover:text-teal-300">
                  GST billing
                </Link>
                <Link to="/trending-products" className="text-slate-300 transition hover:text-teal-300">
                  Trending products
                </Link>
                <Link to="/ai-product-analysis" className="text-slate-300 transition hover:text-teal-300">
                  AI product analysis
                </Link>
                <Link to="/login" className="text-slate-300 transition hover:text-teal-300">
                  {t("login.submit")}
                </Link>
                <Link to="/register" className="text-slate-300 transition hover:text-teal-300">
                  {t("register.submit")}
                </Link>
                <Link to="/contact" className="text-slate-300 transition hover:text-teal-300">
                  {t("marketing.contact")}
                </Link>
              </div>
            </div>

            <div className="text-sm lg:col-span-3">
              <p className="text-xs font-semibold uppercase tracking-[0.16em] text-slate-400">
                Legal &amp; Compliance
              </p>
              <div className="mt-4 flex flex-col gap-2.5">
                <Link to="/privacy" className="text-slate-300 transition hover:text-teal-300">
                  {t("marketing.privacy")}
                </Link>
                <Link to="/terms" className="text-slate-300 transition hover:text-teal-300">
                  Terms of Service
                </Link>
                <Link to="/refund-policy" className="text-slate-300 transition hover:text-teal-300">
                  Refund Policy
                </Link>
                <Link to="/grievance" className="text-slate-300 transition hover:text-teal-300">
                  Grievance Officer
                </Link>
              </div>
            </div>

            <div className="text-sm lg:col-span-3">
              <p className="text-xs font-semibold uppercase tracking-[0.16em] text-slate-400">
                {t("marketing.support")}
              </p>
              <div className="mt-4 space-y-3">
                <a
                  className="flex items-center gap-2.5 break-all text-slate-200 transition hover:text-teal-300"
                  href={`mailto:${site.support.email}`}
                >
                  <Mail size={15} className="shrink-0 text-teal-400" />
                  <span>{site.support.email}</span>
                </a>
                <p className="pt-1 text-xs leading-relaxed text-slate-400">
                  Mon – Sat · Dedicated email support for Flipkart, Meesho &amp; Amazon sellers.
                </p>
              </div>
            </div>
          </div>

          <div className="mt-12 flex flex-col items-start justify-between gap-3 border-t border-white/10 pt-6 text-xs text-slate-400 sm:flex-row sm:items-center">
            <p>
              © {new Date().getFullYear()} {name} · A Shritaji Company. All rights reserved.
            </p>
            <p className="text-slate-500">Built for Indian E-Commerce Sellers</p>
          </div>
        </div>
      </footer>
    </div>
  );
}

export function PublicToolShell({ children }: { children: ReactNode }) {
  return <div className="bg-slate-50 px-4 py-10">{children}</div>;
}
