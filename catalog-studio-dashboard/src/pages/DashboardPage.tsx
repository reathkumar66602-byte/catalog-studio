import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import { BookOpen, Calculator, Camera, Chrome, History, MapPin, Megaphone, Package, Scissors, ShieldAlert, ShoppingBag, Sparkles, Store, TrendingUp } from "lucide-react";
import { useI18n } from "../i18n/LanguageProvider";
import { useAuth } from "../store/auth";
import type { SubscriptionStatus } from "../types";
import { ChannelBars, RevenueLineChart, formatInr } from "../features/analytics/chartPrimitives";
import {
  isStoreSeatOnly,
  storeHasPermission,
  storeSeatRoleLabel,
  type WholesaleStore,
} from "../features/wholesale/wholesale";

type SalesAnalytics = {
  revenue: number | string;
  unitsSold: number;
  orderCount: number;
  averageOrderValue?: number | string;
  returnCancelRate?: number;
  lowStockSkus?: number;
  dailyRevenue: { date: string; revenue: number | string; orders: number }[];
  byChannel: { name: string; revenue: number | string; orders: number }[];
};

export function DashboardPage() {
  const { t } = useI18n();
  const { user } = useAuth();
  const staff = user?.role === "ADMIN" || user?.role === "SUPERADMIN";
  const { data: sub } = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
    enabled: user != null && !staff,
  });
  const storeQuery = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () =>
      ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    enabled: user != null && !staff,
    retry: false,
  });
  const supplierStore = storeQuery.data;
  const seatOnly = isStoreSeatOnly(sub, supplierStore, user?.role);
  const { data, isLoading } = useQuery({
    queryKey: ["dashboard"],
    queryFn: async () => (await api.get("/dashboard")).data.data,
    enabled:
      user != null &&
      user.role !== "TEAM_MEMBER" &&
      !seatOnly &&
      !(Boolean(user.requiresRecharge) && !storeQuery.isFetched),
  });
  const sales = useQuery({
    queryKey: ["sales-analytics", 30],
    queryFn: async () => (await api.get("/analytics/sales", { params: { days: 30 } })).data.data as SalesAnalytics,
    enabled:
      user != null &&
      user.role !== "ADMIN" &&
      user.role !== "SUPERADMIN" &&
      user.role !== "TEAM_MEMBER" &&
      !seatOnly &&
      !(Boolean(user.requiresRecharge) && !storeQuery.isFetched),
  });

  const awaitingFirstPlan = Boolean(sub?.awaitingFirstPlan);
  const needsRecharge = Boolean(
    !seatOnly && !awaitingFirstPlan && (data?.requiresRecharge || sub?.requiresRecharge || user?.requiresRecharge),
  );

  const cards = seatOnly
    ? [
        { label: "Store role", value: storeSeatRoleLabel(supplierStore?.memberRole) },
        { label: "Store", value: supplierStore?.storeName || "—" },
        { label: "Plan", value: "Owner’s supplier plan" },
      ]
    : [
        { label: t("dash.aiThisMonth"), value: data?.aiAnalysesThisMonth ?? 0 },
        {
          label: t("dash.currentPlan"),
          value: awaitingFirstPlan
            ? t("sub.choosePlan")
            : needsRecharge
              ? `${data?.currentPlan ?? "FREE"} (Expired)`
              : (data?.currentPlan ?? "FREE"),
        },
        { label: "Products", value: data?.totalProducts ?? 0 },
        { label: "30d revenue", value: sales.isLoading ? "—" : formatInr(sales.data?.revenue) },
        {
          label: "Avg order value",
          value: sales.isLoading ? "—" : formatInr(sales.data?.averageOrderValue),
        },
        {
          label: "Low-stock SKUs",
          value: sales.isLoading ? "—" : String(sales.data?.lowStockSkus ?? 0),
        },
      ];
  const sellerActions = [
    { to: "/trending", icon: TrendingUp, label: t("nav.trending") },
    { to: "/shoot", icon: Camera, label: t("nav.shoot") },
    { to: "/products/analyze", icon: Sparkles, label: t("nav.productAnalysis") },
    { to: "/inventory", icon: Package, label: t("nav.inventory") },
    { to: "/analytics/sales", icon: TrendingUp, label: "Sales analytics" },
    { to: "/tools/labels", icon: Scissors, label: t("nav.labels") },
    { to: "/tools/meesho-calculator", icon: Calculator, label: t("nav.calculator") },
    { to: "/extension", icon: Chrome, label: t("dash.extension") },
    { to: "/analysis", icon: History, label: t("nav.analysis") },
    { to: "/billing-address", icon: MapPin, label: t("nav.billing") },
  ];
  const firstPlanActions = [
    { to: "/live-stock", icon: Store, label: t("nav.liveStock") },
    { to: "/live-stock/orders", icon: ShoppingBag, label: t("nav.wholesaleOrders") },
    { to: "/promo-campaigns", icon: Megaphone, label: t("nav.promoCampaigns") },
    { to: "/app-guide", icon: BookOpen, label: t("nav.appGuide") },
    ...sellerActions,
  ];
  const seatActions = [
    { to: "/supplier/store", icon: Package, label: t("nav.supplierStore"), permission: "STORE_VIEW" },
    { to: "/supplier/inventory", icon: Package, label: t("nav.supplierInventory"), permission: "PRODUCT_READ" },
    { to: "/supplier/orders", icon: Package, label: t("nav.supplierOrders"), permission: "ORDER_READ" },
    { to: "/supplier/bills", icon: Package, label: t("nav.supplierBills"), permission: "BILL_READ" },
    { to: "/supplier/khata", icon: Package, label: "Khata & Stock Book", permission: "KHATA_MANAGE" },
    { to: "/supplier/coupons", icon: Package, label: t("nav.supplierCoupons"), permission: "COUPON_MANAGE" },
  ].filter((item) => storeHasPermission(supplierStore, item.permission));
  const actions = seatOnly ? seatActions : awaitingFirstPlan ? firstPlanActions : sellerActions;

  const daily = (sales.data?.dailyRevenue || []).map((p) => ({
    date: p.date,
    revenue: Number(p.revenue || 0),
    orders: p.orders,
  }));
  const channels = (sales.data?.byChannel || []).map((r) => ({
    name: r.name,
    revenue: Number(r.revenue || 0),
    orders: r.orders,
  }));

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">{t("dash.title")}</h1>
        <p className="text-slate-500">
          {seatOnly
            ? `${storeSeatRoleLabel(supplierStore?.memberRole)} · this store uses the owner’s supplier plan`
            : t("dash.subtitle")}
        </p>
      </div>

      {awaitingFirstPlan && !seatOnly && (
        <div className="rounded-2xl border border-teal-200 bg-teal-50 px-5 py-4 text-teal-950">
          <p className="font-semibold">Welcome to Catalog Studio</p>
          <p className="mt-2 text-sm leading-relaxed">
            Browse Live Stock, order from supplier stores, request a promotion, and watch App guide videos before you pick a plan.
            Each campaign is quoted and paid when you request it. Shoot, product analysis, labels, and opening a supplier store unlock after subscription.
          </p>
          <div className="mt-4 flex flex-wrap gap-2">
            <Link
              to="/live-stock"
              className="inline-flex rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800"
            >
              Open Live Stock
            </Link>
            <Link
              to="/promo-campaigns"
              className="inline-flex rounded-xl border border-teal-700 px-4 py-2.5 text-sm font-semibold text-teal-800 hover:bg-white"
            >
              Request a campaign
            </Link>
            <Link
              to="/app-guide"
              className="inline-flex rounded-xl border border-teal-700 px-4 py-2.5 text-sm font-semibold text-teal-800 hover:bg-white"
            >
              Watch App guide
            </Link>
            <Link
              to="/subscription"
              className="inline-flex rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              {t("dash.rechargeCta")}
            </Link>
          </div>
        </div>
      )}

      {needsRecharge && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-5 py-4 text-amber-950">
          <p className="flex items-center gap-2 font-semibold">
            <ShieldAlert size={18} />
            {sub?.rechargeHeadline || t("dash.rechargeTitle")}
          </p>
          <p className="mt-2 text-sm leading-relaxed">
            {sub?.accessReadable
              ? "You can still view store bills, orders, inventory, khata, and products, and download GST bill PDFs/Excel. Update, delete, and other actions stay locked until you recharge."
              : sub?.rechargeBody || t("dash.rechargeHint")}
          </p>
          <Link
            to="/subscription"
            className="mt-4 inline-flex rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800"
          >
            {t("dash.rechargeCta")}
          </Link>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {cards.map((card) => (
          <div key={card.label} className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <p className="text-sm text-slate-500">{card.label}</p>
            <p className="mt-2 text-2xl font-semibold">{isLoading ? "—" : card.value}</p>
          </div>
        ))}
      </div>

      {user?.role !== "ADMIN" && user?.role !== "SUPERADMIN" && !seatOnly && (sales.data?.lowStockSkus || 0) > 0 && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
          {sales.data?.lowStockSkus} SKUs need restock.{" "}
          <Link to="/inventory" className="font-semibold text-teal-800">
            Open inventory
          </Link>{" "}
          · cancel/return rate {Number(sales.data?.returnCancelRate || 0).toFixed(1)}%
        </div>
      )}

      {user?.role !== "ADMIN" && user?.role !== "SUPERADMIN" && !seatOnly && (
        <div className="grid gap-4 lg:grid-cols-[1.4fr_1fr]">
          <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <div className="mb-2 flex items-center justify-between gap-2">
              <h2 className="font-medium">Sales last 30 days</h2>
              <Link to="/analytics/sales" className="text-sm text-teal-700">
                Full analytics
              </Link>
            </div>
            <RevenueLineChart points={daily} />
          </section>
          <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <h2 className="mb-4 font-medium">Channel mix</h2>
            <ChannelBars rows={channels.slice(0, 4)} />
          </section>
        </div>
      )}

      <div>
        <h2 className="mb-3 font-medium">{t("dash.quickActions")}</h2>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {actions.map((item) => (
            <Action key={item.to} to={item.to} icon={item.icon} label={item.label} />
          ))}
        </div>
      </div>
    </div>
  );
}

function Action({ to, icon: Icon, label }: { to: string; icon: typeof Scissors; label: string }) {
  return (
    <Link
      to={to}
      className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white px-4 py-4 font-medium hover:border-teal-600 dark:border-slate-800 dark:bg-slate-900"
    >
      <Icon size={18} className="text-teal-700" />
      {label}
    </Link>
  );
}
