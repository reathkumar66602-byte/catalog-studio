import { useState, type ReactNode } from "react";
import { Link, Navigate } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import {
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
  Scissors,
  Sparkles,
  Store,
  TicketPercent,
  TrendingUp,
  Warehouse,
  type LucideIcon,
} from "lucide-react";
import { api } from "../../api/client";
import type { CouponProgramConfig, PublicStoreDiscount } from "../referrals/types";
import { FlipkartLogo, MeeshoLogo, MergePdfLogo } from "../labels/logos";
import { EnquiryForm } from "./EnquiryForm";
import { HeroIllustration } from "./HeroIllustration";
import { formatMoney } from "./format";
import { useSite } from "./useSite";
import { useI18n } from "../../i18n/LanguageProvider";
import { useAuth } from "../../store/auth";
import { ParentCompanyMark } from "../../components/ParentCompanyMark";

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
    return <Navigate to={user.requiresRecharge ? "/subscription" : "/dashboard"} replace />;
  }
  const accentColor = site.branding.accentColor || "#0f766e";
  const activeStoreOffers = storeDiscounts || [];
  const showReferralOffer = Boolean(showRunningDiscounts && couponConfig?.referralProgramEnabled);
  const hasAnyRunningOffer = showRunningDiscounts && (activeStoreOffers.length > 0 || showReferralOffer);

  return (
    <div>
      <section className="relative overflow-hidden text-white" style={{ background: heroBg }}>
        <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_12%_20%,rgba(45,212,191,0.22),transparent_36%),radial-gradient(circle_at_92%_8%,rgba(56,189,248,0.2),transparent_34%)]" />
        <div className="relative mx-auto max-w-6xl px-4 py-16 lg:py-20">
          <div className="grid items-center gap-10 lg:grid-cols-[1.05fr_0.95fr]">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.22em] text-teal-300">{t("land.tagline")}</p>
              <h1 className="mt-3 max-w-xl text-3xl font-semibold leading-tight tracking-tight sm:text-4xl md:text-5xl">{t("land.heroTitle")}</h1>
              <p className="mt-5 max-w-xl text-sm leading-relaxed text-slate-300 md:text-base">{t("land.heroSub")}</p>
              <div className="mt-8 flex flex-wrap gap-3">
                <Link
                  to="/login"
                  className="rounded-full bg-teal-400 px-5 py-2.5 text-sm font-semibold text-slate-950 hover:bg-teal-300"
                >
                  {t("login.submit")}
                </Link>
                <Link
                  to="/register"
                  className="rounded-full border border-white/20 bg-white/5 px-5 py-2.5 text-sm font-semibold text-white hover:bg-white/10"
                >
                  {t("register.submit")}
                </Link>
              </div>
            </div>
            <HeroIllustration />
          </div>
          <div className="mt-12 grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
            <ServiceChip logo={<FlipkartLogo className="h-11 w-11" />} label={t("land.fkCrop")} hint={t("land.fkHint")} />
            <ServiceChip logo={<MeeshoLogo className="h-11 w-11" />} label={t("land.meCrop")} hint={t("land.meHint")} />
            <ServiceChip logo={<MergePdfLogo className="h-11 w-11" />} label={t("land.merge")} hint={t("land.mergeHint")} />
            <ServiceChip logo={<CalcMark />} label={t("land.profit")} hint={t("land.profitHint")} />
            <ServiceChip logo={<ExtMark />} label={t("land.extChip")} hint={t("land.extHint")} />
            <ServiceChip logo={<ChipMark icon={TrendingUp} tone="violet" />} label={t("land.trendChip")} hint={t("land.trendHint")} />
            <ServiceChip logo={<ChipMark icon={Camera} tone="rose" />} label={t("land.shootChip")} hint={t("land.shootHint")} />
            <ServiceChip logo={<ChipMark icon={Sparkles} tone="amber" />} label={t("land.analyzeChip")} hint={t("land.analyzeHint")} />
            <ServiceChip logo={<ChipMark icon={Store} tone="emerald" />} label={t("land.stockChip")} hint={t("land.stockHint")} />
            <ServiceChip logo={<ChipMark icon={GraduationCap} tone="indigo" />} label={t("land.tutorChip")} hint={t("land.tutorHint")} />
            <ServiceChip logo={<ChipMark icon={ClipboardList} tone="sky" />} label={t("land.omsChip")} hint={t("land.omsHint")} />
            <ServiceChip logo={<ChipMark icon={Warehouse} tone="teal" />} label={t("land.supplierChip")} hint={t("land.supplierHint")} />
            <ServiceChip logo={<ChipMark icon={Megaphone} tone="rose" />} label={t("land.promoChip")} hint={t("land.promoHint")} />
            <ServiceChip logo={<ChipMark icon={Package} tone="amber" />} label={t("land.inventoryChip")} hint={t("land.inventoryHint")} />
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-4 py-10">
        <ParentCompanyMark productName={site.branding.siteName || "Catalog Studio"} />
      </section>

      <section className="mx-auto max-w-6xl px-4 py-14">
        <h2 className="text-2xl font-semibold">{t("land.offers")}</h2>
        <p className="mt-2 max-w-2xl text-slate-600">{t("land.offersSub")}</p>
        <div className="mt-6 grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          <Feature icon={Scissors} title={t("land.featCrop")} text={t("land.featCropText")} />
          <Feature icon={Calculator} title={t("land.featCalc")} text={t("land.featCalcText")} />
          <Feature icon={Chrome} title={t("land.featExt")} text={t("land.featExtText")} />
          <Feature icon={TrendingUp} title={t("land.featTrend")} text={t("land.featTrendText")} />
          <Feature icon={Camera} title={t("land.featShoot")} text={t("land.featShootText")} />
          <Feature icon={Sparkles} title={t("land.featAnalyze")} text={t("land.featAnalyzeText")} />
          <Feature icon={Store} title={t("land.featStock")} text={t("land.featStockText")} />
          <Feature icon={GraduationCap} title={t("land.featTutorials")} text={t("land.featTutorialsText")} />
          <Feature icon={ClipboardList} title={t("land.featOms")} text={t("land.featOmsText")} />
          <Feature icon={Warehouse} title={t("land.featSupplier")} text={t("land.featSupplierText")} />
          <Feature icon={Megaphone} title={t("land.featPromo")} text={t("land.featPromoText")} />
          <Feature icon={Package} title={t("land.featInventory")} text={t("land.featInventoryText")} />
        </div>
      </section>

      {hasAnyRunningOffer && (
        <section className="bg-slate-50">
          <div className="mx-auto max-w-6xl space-y-6 px-4 py-14">
            <div className="flex flex-wrap items-end justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.2em] text-teal-700">Live offers</p>
                <h2 className="mt-1 text-2xl font-semibold text-slate-900">Current running discounts</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Admin-verified wholesale store coupons and referral rewards currently active on Catalog Studio.
                </p>
              </div>
              <Link
                to="/register"
                className="rounded-full bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800"
              >
                Create account to redeem
              </Link>
            </div>

            <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
              {showReferralOffer && couponConfig && (
                <div
                  className="flex flex-col justify-between rounded-3xl border border-teal-200 bg-gradient-to-br from-teal-50 via-white to-sky-50 p-6"
                  style={{ borderTopColor: accentColor, borderTopWidth: 4 }}
                >
                  <div>
                    <div className="inline-flex items-center gap-1.5 rounded-full bg-teal-100 px-2.5 py-1 text-xs font-semibold text-teal-800">
                      <Gift size={13} /> Refer &amp; Earn
                    </div>
                    <h3 className="mt-3 text-xl font-bold text-slate-900">
                      {couponConfig.referralRewardType === "PERCENT"
                        ? `${Number(couponConfig.referralRewardValue)}% OFF`
                        : `${formatMoney(couponConfig.referralRewardValue)} OFF`}{" "}
                      1-time reward coupon
                    </h3>
                    <p className="mt-2 text-sm text-slate-600">
                      Share your personal referral code from your menu. When a friend signs up &amp; verifies, you unlock a
                      single-use discount coupon valid on any payment.
                    </p>
                  </div>
                  <Link
                    to="/register"
                    className="mt-4 inline-flex items-center justify-center rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800"
                  >
                    Get your referral code
                  </Link>
                </div>
              )}

              {activeStoreOffers.map((offer) => (
                <StoreDiscountCard key={offer.couponId} offer={offer} accent={accentColor} />
              ))}
            </div>
          </div>
        </section>
      )}

      <section className="mx-auto max-w-3xl px-4 py-14">
        <EnquiryForm />
      </section>
    </div>
  );
}

function ServiceChip({ logo, label, hint }: { logo: ReactNode; label: string; hint: string }) {
  return (
    <div className="flex items-center gap-3 rounded-2xl bg-white px-4 py-3.5 text-slate-900 shadow-[0_10px_30px_-18px_rgba(15,23,42,0.45)] ring-1 ring-white/70 xl:flex-col xl:items-start">
      {logo}
      <div>
        <p className="text-sm font-semibold leading-snug">{label}</p>
        <p className="mt-1 text-xs leading-snug text-slate-500">{hint}</p>
      </div>
    </div>
  );
}

function Feature({
  icon: Icon,
  title,
  text,
}: {
  icon: LucideIcon;
  title: string;
  text: string;
}) {
  return (
    <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
      <Icon className="text-teal-700" size={22} />
      <h3 className="mt-3 text-lg font-semibold">{title}</h3>
      <p className="mt-2 text-sm text-slate-600">{text}</p>
    </div>
  );
}

function Item({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-slate-500">{label}</dt>
      <dd className="font-medium">{value}</dd>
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

const CHIP_TONES = {
  teal: "bg-teal-700",
  sky: "bg-sky-800",
  violet: "bg-violet-700",
  rose: "bg-rose-700",
  amber: "bg-amber-600",
  emerald: "bg-emerald-700",
  indigo: "bg-indigo-700",
} as const;

function ChipMark({ icon: Icon, tone }: { icon: LucideIcon; tone: keyof typeof CHIP_TONES }) {
  return (
    <div className={`flex h-11 w-11 items-center justify-center rounded-xl text-white ${CHIP_TONES[tone]}`}>
      <Icon size={18} />
    </div>
  );
}

function CalcMark() {
  return <ChipMark icon={Calculator} tone="teal" />;
}

function ExtMark() {
  return <ChipMark icon={Chrome} tone="sky" />;
}
