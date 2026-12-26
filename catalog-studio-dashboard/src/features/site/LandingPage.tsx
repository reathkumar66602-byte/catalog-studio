import { useState } from "react";
import { Link, Navigate } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import {
  ArrowRight,
  Calculator,
  Camera,
  Check,
  Chrome,
  ClipboardList,
  Copy,
  Gift,
  GraduationCap,
  Megaphone,
  Package,
  Receipt,
  Scissors,
  ShieldCheck,
  Sparkles,
  Store,
  TicketPercent,
  TrendingUp,
  Warehouse,
  Zap,
  type LucideIcon,
} from "lucide-react";
import { api } from "../../api/client";
import type { CouponProgramConfig, PublicStoreDiscount } from "../referrals/types";
import { AmazonLogo, FlipkartLogo, MeeshoLogo } from "../labels/logos";
import { EnquiryForm } from "./EnquiryForm";
import { HeroIllustration } from "./HeroIllustration";
import { formatMoney } from "./format";
import { useSite } from "./useSite";
import { useI18n } from "../../i18n/LanguageProvider";
import { useAuth } from "../../store/auth";
import { postAuthDestination } from "../../routes/roles";

export function LandingPage() {
  const { user, ready } = useAuth();
  const site = useSite();
  const { t } = useI18n();
  const heroBg = site.branding.heroBackground || "#07111f";

  const { data: couponConfig } = useQuery({
    queryKey: ["referral-config"],
    queryFn: async () => (await api.get("/referrals/config")).data.data as CouponProgramConfig,
    staleTime: 60_000,
    retry: false,
  });

  const showRunningDiscounts = Boolean(couponConfig?.landingDiscountsEnabled);

  const { data: storeDiscounts } = useQuery({
    queryKey: ["public-store-discounts"],
    queryFn: async () => (await api.get("/wholesale/public-discounts")).data.data as PublicStoreDiscount[],
    enabled: showRunningDiscounts,
    staleTime: 60_000,
    retry: false,
  });

  if (ready && user) {
    return <Navigate to={postAuthDestination(user)} replace />;
  }
  const accentColor = site.branding.accentColor || "#0f766e";
  const activeStoreOffers = storeDiscounts || [];
  const showReferralOffer = Boolean(showRunningDiscounts && couponConfig?.referralProgramEnabled);
  const hasAnyRunningOffer = showRunningDiscounts && (activeStoreOffers.length > 0 || showReferralOffer);

  return (
    <div>
      <section className="relative overflow-hidden text-white" style={{ background: heroBg }}>
        <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_12%_20%,rgba(45,212,191,0.22),transparent_38%),radial-gradient(circle_at_92%_10%,rgba(56,189,248,0.18),transparent_36%)]" />
        <div className="relative mx-auto max-w-6xl px-4 py-16 lg:py-24">
          <div className="grid items-center gap-12 lg:grid-cols-[1.08fr_0.92fr]">
            <div>
              <div className="inline-flex items-center gap-2 rounded-full border border-teal-400/25 bg-teal-400/10 px-3.5 py-1 text-xs font-semibold uppercase tracking-[0.2em] text-teal-300">
                <Sparkles size={13} />
                {t("land.tagline")}
              </div>
              <h1 className="mt-5 max-w-xl text-3xl font-bold leading-[1.12] tracking-tight sm:text-4xl md:text-5xl">
                {t("land.heroTitle")}
              </h1>
              <p className="mt-5 max-w-xl text-sm leading-relaxed text-slate-300 md:text-base">
                {t("land.heroSub")}
              </p>

              <div className="mt-8 flex flex-wrap items-center gap-3">
                <Link
                  to="/register"
                  className="inline-flex items-center gap-2 rounded-full bg-teal-400 px-6 py-3 text-sm font-semibold text-slate-950 shadow-lg shadow-teal-500/20 transition hover:bg-teal-300"
                >
                  {t("register.submit")}
                  <ArrowRight size={16} />
                </Link>
                <Link
                  to="/meesho-shipping-label-crop"
                  className="rounded-full border border-white/20 bg-white/5 px-6 py-3 text-sm font-semibold text-white transition hover:bg-white/10"
                >
                  Try Meesho label crop
                </Link>
              </div>

              <div className="mt-8 flex flex-wrap items-center gap-3 border-t border-white/10 pt-6">
                <span className="text-xs font-medium uppercase tracking-[0.16em] text-slate-400">
                  Built for Indian sellers on
                </span>
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs font-medium text-slate-200">
                    <FlipkartLogo className="h-4 w-4 rounded-md" /> Flipkart
                  </span>
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs font-medium text-slate-200">
                    <MeeshoLogo className="h-4 w-4 rounded-md" /> Meesho
                  </span>
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs font-medium text-slate-200">
                    <AmazonLogo className="h-4 w-4 rounded-md" /> Amazon
                  </span>
                </div>
              </div>
            </div>
            <HeroIllustration />
          </div>

          <div className="mt-14 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <HeroPillar
              icon={Zap}
              title="Instant Label & Margin Tools"
              text="Crop Flipkart/Meesho PDFs and calculate GST & RTO margins in seconds."
            />
            <HeroPillar
              icon={Sparkles}
              title="AI Catalog & Shoot Studio"
              text="Generate studio-grade model shots and marketplace-ready product attributes."
            />
            <HeroPillar
              icon={ClipboardList}
              title="Unified OMS & Inventory"
              text="Manage multi-marketplace orders, stock levels, and fulfillment from one board."
            />
            <HeroPillar
              icon={ShieldCheck}
              title="Verified Wholesale & GST"
              text="Book live supplier stock, apply verified coupons, and download GST invoices."
            />
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-4 py-16 lg:py-20">
        <div className="max-w-2xl">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-teal-700">
            All-in-one seller suite
          </p>
          <h2 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">{t("land.offers")}</h2>
          <p className="mt-2 text-sm leading-relaxed text-slate-600 md:text-base">{t("land.offersSub")}</p>
        </div>
        <div className="mt-10 grid gap-5 md:grid-cols-2 lg:grid-cols-3">
          <Feature icon={Scissors} tone="teal" category="Fulfillment" title={t("land.featCrop")} text={t("land.featCropText")} to="/meesho-shipping-label-crop" />
          <Feature icon={Calculator} tone="emerald" category="Pricing" title={t("land.featCalc")} text={t("land.featCalcText")} to="/calculator" />
          <Feature icon={Chrome} tone="sky" category="Automation" title={t("land.featExt")} text={t("land.featExtText")} to="/chrome-extension" />
          <Feature icon={TrendingUp} tone="violet" category="Research" title={t("land.featTrend")} text={t("land.featTrendText")} to="/trending-products" />
          <Feature icon={Camera} tone="rose" category="AI Studio" title={t("land.featShoot")} text={t("land.featShootText")} />
          <Feature icon={Sparkles} tone="amber" category="AI Studio" title={t("land.featAnalyze")} text={t("land.featAnalyzeText")} to="/ai-product-analysis" />
          <Feature icon={Store} tone="emerald" category="Wholesale" title={t("land.featStock")} text={t("land.featStockText")} to="/wholesale-live-stock" />
          <Feature icon={GraduationCap} tone="indigo" category="Academy" title={t("land.featTutorials")} text={t("land.featTutorialsText")} />
          <Feature icon={ClipboardList} tone="sky" category="Operations" title={t("land.featOms")} text={t("land.featOmsText")} />
          <Feature icon={Warehouse} tone="teal" category="Wholesale" title={t("land.featSupplier")} text={t("land.featSupplierText")} />
          <Feature icon={Megaphone} tone="rose" category="Growth" title={t("land.featPromo")} text={t("land.featPromoText")} />
          <Feature icon={Package} tone="amber" category="Operations" title={t("land.featInventory")} text={t("land.featInventoryText")} to="/inventory-management" />
          <Feature icon={Receipt} tone="emerald" category="Billing" title="GST billing" text="Save GST billing details, review payments, and download wholesale tax invoices." to="/gst-billing" />
        </div>
      </section>

      {hasAnyRunningOffer && (
        <section className="border-y border-slate-200/80 bg-gradient-to-b from-slate-50 to-white">
          <div className="mx-auto max-w-6xl space-y-8 px-4 py-16">
            <div className="max-w-2xl">
              <div className="inline-flex items-center gap-2 rounded-full border border-teal-200 bg-teal-50/80 px-3 py-1 text-xs font-semibold uppercase tracking-[0.18em] text-teal-800">
                <span className="h-1.5 w-1.5 rounded-full bg-teal-600" />
                Live offers
              </div>
              <h2 className="mt-3 text-3xl font-bold tracking-tight text-slate-900">
                Current running discounts
              </h2>
              <p className="mt-2 text-sm leading-relaxed text-slate-600">
                Verified referral rewards and admin-approved wholesale store offers currently active on Catalog Studio.
              </p>
            </div>

            {showReferralOffer && couponConfig && (
              <div className="relative overflow-hidden rounded-3xl border border-slate-200 bg-white shadow-[0_20px_50px_-24px_rgba(15,23,42,0.18)]">
                <div
                  className="h-1.5 w-full"
                  style={{ background: `linear-gradient(90deg, ${accentColor}, #0d9488, #0284c7)` }}
                />
                <div className="grid items-center gap-8 p-6 sm:p-8 lg:grid-cols-12 lg:p-10">
                  <div className="space-y-4 lg:col-span-7">
                    <div className="inline-flex items-center gap-1.5 rounded-full bg-teal-50 px-3 py-1 text-xs font-semibold text-teal-800 ring-1 ring-inset ring-teal-200">
                      <Gift size={13} /> Refer &amp; Earn Program
                    </div>
                    <h3 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
                      Unlock a{" "}
                      <span className="text-teal-700">
                        {couponConfig.referralRewardType === "PERCENT"
                          ? `${Number(couponConfig.referralRewardValue)}% OFF`
                          : `${formatMoney(couponConfig.referralRewardValue)} OFF`}
                      </span>{" "}
                      1-time reward coupon
                    </h3>
                    <p className="max-w-xl text-sm leading-relaxed text-slate-600">
                      Share your personal referral code from your dashboard menu. As soon as a friend signs up and
                      verifies their account, your single-use reward coupon is automatically unlocked.
                    </p>
                    <div className="grid gap-3 pt-2 sm:grid-cols-3">
                      <div className="flex items-start gap-2 text-xs text-slate-600">
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-teal-100 text-[11px] font-bold text-teal-800">
                          1
                        </span>
                        <span>Share your unique code with fellow sellers</span>
                      </div>
                      <div className="flex items-start gap-2 text-xs text-slate-600">
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-teal-100 text-[11px] font-bold text-teal-800">
                          2
                        </span>
                        <span>Friend signs up &amp; verifies their account</span>
                      </div>
                      <div className="flex items-start gap-2 text-xs text-slate-600">
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-teal-100 text-[11px] font-bold text-teal-800">
                          3
                        </span>
                        <span>Redeem on subscriptions, promotions, store seats, or wholesale</span>
                      </div>
                    </div>
                  </div>

                  <div className="flex flex-col justify-between rounded-2xl bg-gradient-to-br from-slate-900 via-slate-900 to-teal-950 p-6 text-white lg:col-span-5">
                    <div>
                      <p className="text-xs font-semibold uppercase tracking-[0.18em] text-teal-300">
                        Instant Seller Reward
                      </p>
                      <p className="mt-2 text-4xl font-extrabold tracking-tight text-white">
                        {couponConfig.referralRewardType === "PERCENT"
                          ? `${Number(couponConfig.referralRewardValue)}% OFF`
                          : `${formatMoney(couponConfig.referralRewardValue)} OFF`}
                      </p>
                      <p className="mt-1.5 text-xs text-slate-300">
                        Single-use coupon · Valid across all Catalog Studio payments
                      </p>
                    </div>
                    <Link
                      to="/register"
                      className="mt-6 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-teal-500 px-5 py-3 text-sm font-semibold text-slate-950 transition hover:bg-teal-400"
                    >
                      Get your referral code
                      <ArrowRight size={16} />
                    </Link>
                  </div>
                </div>
              </div>
            )}

            {activeStoreOffers.length > 0 && (
              <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
                {activeStoreOffers.map((offer) => (
                  <StoreDiscountCard key={offer.couponId} offer={offer} accent={accentColor} />
                ))}
              </div>
            )}
          </div>
        </section>
      )}

      <section className="mx-auto max-w-6xl px-4 py-16">
        <EnquiryForm />
      </section>
    </div>
  );
}

function HeroPillar({
  icon: Icon,
  title,
  text,
}: {
  icon: LucideIcon;
  title: string;
  text: string;
}) {
  return (
    <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-4 backdrop-blur-sm transition hover:border-teal-400/30 hover:bg-white/[0.07]">
      <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-teal-400/15 text-teal-300">
        <Icon size={18} />
      </div>
      <p className="mt-3 text-sm font-semibold text-white">{title}</p>
      <p className="mt-1 text-xs leading-relaxed text-slate-300">{text}</p>
    </div>
  );
}

const FEATURE_TONES = {
  teal: "bg-teal-50 text-teal-700 ring-teal-200/80",
  sky: "bg-sky-50 text-sky-700 ring-sky-200/80",
  violet: "bg-violet-50 text-violet-700 ring-violet-200/80",
  rose: "bg-rose-50 text-rose-700 ring-rose-200/80",
  amber: "bg-amber-50 text-amber-700 ring-amber-200/80",
  emerald: "bg-emerald-50 text-emerald-700 ring-emerald-200/80",
  indigo: "bg-indigo-50 text-indigo-700 ring-indigo-200/80",
} as const;

function Feature({
  icon: Icon,
  tone,
  category,
  title,
  text,
  to,
}: {
  icon: LucideIcon;
  tone: keyof typeof FEATURE_TONES;
  category: string;
  title: string;
  text: string;
  to?: string;
}) {
  const className =
    "group flex flex-col rounded-3xl border border-slate-200/90 bg-white p-6 shadow-sm transition duration-200 hover:-translate-y-0.5 hover:border-teal-300 hover:shadow-[0_16px_40px_-24px_rgba(15,23,42,0.28)]";
  const body = (
    <>
      <div className="flex items-center justify-between gap-3">
        <div
          className={`flex h-11 w-11 items-center justify-center rounded-2xl ring-1 ring-inset ${FEATURE_TONES[tone]}`}
        >
          <Icon size={20} />
        </div>
        <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-semibold uppercase tracking-wider text-slate-600">
          {category}
        </span>
      </div>
      <h3 className="mt-4 text-base font-semibold text-slate-900 group-hover:text-teal-800">{title}</h3>
      <p className="mt-2 text-sm leading-relaxed text-slate-600">{text}</p>
    </>
  );
  if (to) {
    return (
      <Link to={to} className={className}>
        {body}
      </Link>
    );
  }
  return (
    <div className={className}>
      {body}
    </div>
  );
}

function StoreDiscountCard({ offer, accent }: { offer: PublicStoreDiscount; accent: string }) {
  const [copied, setCopied] = useState(false);
  const discountLabel =
    offer.discountType === "FIXED"
      ? `${formatMoney(offer.discountValue)} off`
      : `${Number(offer.discountValue)}% off`;
  return (
    <div
      className="flex flex-col justify-between rounded-3xl border border-slate-200 bg-white p-6"
      style={{ borderTopColor: accent, borderTopWidth: 4 }}
    >
      <div>
        <div className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-800">
          <TicketPercent size={13} /> {offer.storeName}
        </div>
        <p className="mt-3 font-mono text-2xl font-bold tracking-wide text-slate-900">{offer.code}</p>
        <p className="mt-1 text-sm font-semibold text-teal-800">{discountLabel}</p>
        <p className="mt-1.5 text-xs text-slate-500">
          Redeem when ordering wholesale products from {offer.storeName}
          {offer.minOrder && Number(offer.minOrder) > 0 ? ` · Min order ${formatMoney(offer.minOrder)}` : ""}
          {offer.oneTimePerBuyer ? " · 1x per buyer" : ""}
        </p>
      </div>
      <button
        type="button"
        className="mt-4 inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 px-3 py-2 text-sm font-medium hover:bg-slate-50"
        onClick={async () => {
          await navigator.clipboard.writeText(offer.code);
          setCopied(true);
          setTimeout(() => setCopied(false), 2000);
        }}
      >
        {copied ? <Check size={14} /> : <Copy size={14} />}
        {copied ? "Copied!" : "Copy code"}
      </button>
    </div>
  );
}
