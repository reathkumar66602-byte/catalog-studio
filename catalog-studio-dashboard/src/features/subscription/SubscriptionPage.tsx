import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ShieldAlert } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import type { PlanCard, SubscriptionStatus } from "../../types";
import { useI18n } from "../../i18n/LanguageProvider";
import {
  billedPhrase,
  cycleUnit,
  includesStore,
  isUnlimited,
  planGroup,
  planTitle,
  storeStaffUsers,
  termMonths,
} from "./planDisplay";

type AddonCheckout = {
  orderId: string;
  status?: string;
  extraSeats?: number;
};

type PlanFilter = "all" | "supplier";

function quota(value: unknown) {
  const count = Number(value);
  return Number.isFinite(count) ? count.toLocaleString("en-IN") : "—";
}

function includesTutorials(plan: PlanCard) {
  const flag = plan.features?.ecommerceTutorials;
  return flag === true || flag === "true" || (typeof flag === "string" && flag.trim().length > 0);
}

export function SubscriptionPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [params] = useSearchParams();
  const initialFilter = (params.get("filter") || "all").toLowerCase();
  const [filter, setFilter] = useState<PlanFilter>(initialFilter === "supplier" ? "supplier" : "all");
  const addonOrder = (params.get("addon_order") || "").trim();
  const [addonNotice, setAddonNotice] = useState("");
  const [addonError, setAddonError] = useState("");

  const { data: current } = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
  });
  const { data: plans } = useQuery({
    queryKey: ["plans"],
    queryFn: async () => (await api.get("/subscriptions/plans")).data.data as PlanCard[],
  });
  const refreshAddon = useMutation({
    mutationFn: async (orderId: string) =>
      (await api.post(`/store-seats/payments/${encodeURIComponent(orderId)}/refresh`)).data.data as AddonCheckout,
    onSuccess: async (payment) => {
      if (payment.status === "PAID") {
        setAddonNotice(
          `Payment received. ${payment.extraSeats || 3} extra store users from the earlier add-on payment are now on your store.`,
        );
        await qc.invalidateQueries({ queryKey: ["ws-supplier-team-quota"] });
      } else {
        setAddonNotice("Waiting for Cashfree confirmation of the earlier extra-user payment.");
      }
    },
    onError: (err) => setAddonError(apiErrorMessage(err, "Could not confirm add-on payment")),
  });

  useEffect(() => {
    if (!addonOrder) return;
    refreshAddon.mutate(addonOrder);
    // Confirm Cashfree return even if the owner only reloads Subscription.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [addonOrder]);

  const locked = Boolean(current?.requiresRecharge && !current?.awaitingFirstPlan);
  const grouped = useMemo(() => {
    const rows = (plans || []).filter((plan) => plan.purchasable && planGroup(plan) !== "tutorial");
    const by = (group: "seller" | "supplier" | "pro_plus") =>
      rows
        .filter((plan) => planGroup(plan) === group)
        .sort((a, b) => termMonths(a) - termMonths(b) || Number(a.price) - Number(b.price));
    return {
      seller: by("seller"),
      supplier: by("supplier"),
      proPlus: by("pro_plus"),
    };
  }, [plans]);

  function choose(name: string) {
    void qc.invalidateQueries({ queryKey: ["sub"] });
    navigate(`/subscription/pay?plan=${encodeURIComponent(name)}`);
  }

  const statusLabel = useMemo(() => {
    if (!current) return t("sub.loading");
    if (current.trialActive) {
      return current.daysRemaining <= 0
        ? t("sub.trialToday")
        : t("sub.trialDays", { days: current.daysRemaining });
    }
    if (current.accessEntitled) return t("sub.planActive", { plan: current.plan });
    if (current.effectiveStatus === "PAYMENT_PENDING") return t("sub.pending");
    if (current.awaitingFirstPlan) return t("sub.choosePlan");
    return t("sub.ended");
  }, [current, t]);

  const showSeller = filter === "all";
  const showSupplier = filter === "all" || filter === "supplier";

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">{t("app.subTitle")}</h1>
          <p className="text-slate-500">{statusLabel}</p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-2 text-sm text-slate-600">
            <span className="font-medium">{t("sub.filterLabel")}</span>
            <select
              value={filter}
              onChange={(e) => setFilter(e.target.value as PlanFilter)}
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-800"
            >
              <option value="all">{t("sub.filterAll")}</option>
              <option value="supplier">{t("sub.filterSupplier")}</option>
            </select>
          </label>
          <Link to="/transactions" className="text-sm font-medium text-teal-700 hover:underline">
            View transactions & bills
          </Link>
        </div>
      </div>

      {current?.trialActive && (
        <div className="rounded-2xl border border-teal-200 bg-teal-50 px-5 py-4 text-sm text-teal-900">
          {t("sub.trialBanner", {
            days: current.trialDaysConfigured,
            plan: current.plan,
            end: current.endDate || t("sub.ended"),
          })}
        </div>
      )}

      {locked && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-5 py-4 text-amber-950">
          <p className="flex items-center gap-2 font-semibold">
            <ShieldAlert size={18} />
            {current?.rechargeHeadline || t("sub.recharge")}
          </p>
          <p className="mt-2 text-sm leading-relaxed">
            {current?.accessReadable
              ? "You can still view store bills, orders, inventory, khata, and products, and download GST bill PDFs/Excel. Update, delete, and other actions stay locked until you recharge."
              : current?.rechargeBody}
          </p>
        </div>
      )}

      {current?.pendingPlan && current.effectiveStatus === "PAYMENT_PENDING" && (
        <div className="rounded-2xl border border-slate-200 bg-white px-5 py-4 text-sm text-slate-700">
          Payment pending for <span className="font-semibold">{current.pendingPlan}</span>.{" "}
          <button
            type="button"
            className="font-medium text-teal-700 hover:underline"
            onClick={() => navigate(`/subscription/pay?plan=${encodeURIComponent(current.pendingPlan || "")}`)}
          >
            Continue to payment
          </button>
        </div>
      )}

      {addonNotice && (
        <p className="rounded-2xl border border-teal-200 bg-teal-50 px-5 py-4 text-sm text-teal-900">{addonNotice}</p>
      )}
      {addonError && <p className="text-sm text-red-600">{addonError}</p>}

      {showSeller && (
        <>
          <PlanSection
            title="Seller plans"
            subtitle="Monthly tools for listings, photos, and labels. Ecommerce tutorials are included on plans above ₹499."
            plans={grouped.seller}
            current={current}
            onChoose={choose}
            t={t}
          />
          <PlanSection
            title="PRO+ and BUSINESS"
            subtitle="High-volume monthly autofill, AI shoot photos, trending products, unlimited label crop, and ecommerce tutorials. PRO+ is one month without a store. BUSINESS half-year and yearly include a GST wholesale store."
            plans={grouped.proPlus}
            current={current}
            onChoose={choose}
            t={t}
          />
        </>
      )}
      {showSupplier && (
        <PlanSection
          title="Supplier"
          subtitle="GST-verified wholesale store. The same tools on every term, with the yearly plan at ₹1,199."
          plans={grouped.supplier}
          current={current}
          onChoose={choose}
          t={t}
        />
      )}
    </div>
  );
}

function PlanSection({
  title,
  subtitle,
  plans,
  current,
  onChoose,
  t,
}: {
  title: string;
  subtitle: string;
  plans: PlanCard[];
  current?: SubscriptionStatus;
  onChoose: (name: string) => void;
  t: (key: string, vars?: Record<string, string | number>) => string;
}) {
  if (!plans.length) return null;
  return (
    <section className="space-y-3">
      <div>
        <h2 className="text-lg font-semibold">{title}</h2>
        <p className="text-sm text-slate-500">{subtitle}</p>
      </div>
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {plans.map((plan) => (
          <PlanCardView key={plan.name} plan={plan} current={current} onChoose={onChoose} t={t} />
        ))}
      </div>
    </section>
  );
}

function PlanCardView({
  plan,
  current,
  onChoose,
  t,
}: {
  plan: PlanCard;
  current?: SubscriptionStatus;
  onChoose: (name: string) => void;
  t: (key: string, vars?: Record<string, string | number>) => string;
}) {
  const active = current?.plan === plan.name && current.accessEntitled;
  const store = includesStore(plan);
  const staffUsers = storeStaffUsers(plan);
  const tutorials = includesTutorials(plan);
  const unlimited = isUnlimited(plan.features);
  const months = termMonths(plan);
  const monthly = months > 1 ? Math.round(Number(plan.price) / months) : null;
  const badge = typeof plan.features?.badge === "string" ? plan.features.badge : "";
  return (
    <article
      className={`flex flex-col rounded-2xl border p-5 ${
        active ? "border-teal-700 bg-teal-50" : "border-slate-200 bg-white"
      }`}
    >
      <div className="flex items-center justify-between gap-2">
        <h3 className="font-semibold">{planTitle(plan)}</h3>
        <div className="flex flex-wrap justify-end gap-1">
          {badge && (
            <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[11px] font-semibold text-amber-900">
              {badge}
            </span>
          )}
          {store && (
            <span className="rounded-full bg-teal-100 px-2 py-0.5 text-[11px] font-semibold text-teal-800">
              Wholesale store
            </span>
          )}
        </div>
      </div>
      <p className="mt-2 text-3xl font-semibold">
        ₹{Number(plan.price).toLocaleString("en-IN")}
        <span className="ml-1 text-sm font-normal text-slate-500">/ {cycleUnit(plan.billingCycle)}</span>
      </p>
      <p className="mt-1 text-xs text-slate-500">
        {monthly ? `₹${monthly.toLocaleString("en-IN")} a month, ${billedPhrase(plan.billingCycle)}` : "Taxes and promo applied on the next step"}
      </p>
      {monthly && <p className="mt-1 text-xs text-slate-500">Taxes and promo applied on the next step</p>}
      <ul className="mt-4 flex-1 space-y-1 text-sm text-slate-600">
        {unlimited ? (
          <>
            <li>Unlimited autofill</li>
            <li>Unlimited shoot photos</li>
            <li>Unlimited trending products</li>
          </>
        ) : (
          <>
            <li>{t("sub.aiMonth", { n: quota(plan.features?.monthlyAiAnalyses) })}</li>
            <li>{t("sub.shootMonth", { n: quota(plan.features?.monthlyShootPhotos) })}</li>
            <li>{t("sub.trendingMonth", { n: quota(plan.features?.monthlyTrendingProducts) })}</li>
          </>
        )}
        <li>{t("sub.labelUnlimited")}</li>
        {tutorials && <li>{t("sub.ecommerceTutorials")}</li>}
        {store && <li className="font-medium text-teal-800">GST-verified wholesale store</li>}
        {staffUsers > 0 && (
          <li className="font-medium text-teal-800">Create {staffUsers} store users · owner not counted</li>
        )}
      </ul>
      <button
        type="button"
        onClick={() => onChoose(plan.name)}
        className="mt-5 rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-medium text-white hover:bg-teal-800"
      >
        {active ? t("sub.extend") : t("sub.rechargePlan")}
      </button>
    </article>
  );
}
