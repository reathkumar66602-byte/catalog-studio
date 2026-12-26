import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import {
  Activity,
  Calculator,
  Camera,
  ChevronDown,
  Chrome,
  CreditCard,
  Boxes,
  ClipboardList,
  Cloud,
  Gift,
  Globe,
  Headphones,
  History,
  KeyRound,
  LayoutDashboard,
  LifeBuoy,
  LogOut,
  Megaphone,
  TrendingUp,
  Mail,
  MapPin,
  Menu,
  Package,
  PackageCheck,
  PlayCircle,
  Plug,
  BookMarked,
  BookOpen,
  GraduationCap,
  Receipt,
  Scissors,
  Settings,
  Shield,
  ShoppingBag,
  Sparkles,
  Store,
  TicketPercent,
  Users,
  Wallet,
  Warehouse,
  Wrench,
  X,
} from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { useAuth } from "../store/auth";
import { api } from "../api/client";
import type { AccountProfile, SubscriptionStatus, UserSummary } from "../types";
import type { LocaleCode } from "../i18n/catalog";
import { useI18n } from "../i18n/LanguageProvider";
import { LanguageSelect } from "../i18n/LanguageSelect";
import { NotificationBell } from "../features/notifications/NotificationBell";
import { isStaff, isSuperAdmin, roleLabel } from "../routes/roles";
import {
  canAccessSupplierWorkspace,
  isStoreSeatOnly,
  markStoreSeatSession,
  storeHasPermission,
  storeSeatRoleLabel,
  type WholesaleStore,
} from "../features/wholesale/wholesale";

type MenuLink = {
  to: string;
  label: string;
  icon: typeof LayoutDashboard;
  feature?: string;
  superAdminOnly?: boolean;
  /** Visible only when the plan allows running a wholesale supplier store. */
  supplierOnly?: boolean;
  /** StorePermission name required for team seats. */
  storePermission?: string;
};

type MenuGroup = {
  id: string;
  label: string;
  icon: typeof LayoutDashboard;
  links: MenuLink[];
};

export function AppLayout() {
  const { user, updateUser, logout } = useAuth();
  const { t, locale } = useI18n();
  const navigate = useNavigate();
  const location = useLocation();
  const [desktopOpen, setDesktopOpen] = useState(true);
  const [mobileOpen, setMobileOpen] = useState(false);
  const { data: access } = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
    enabled: Boolean(user),
    staleTime: 30_000,
  });
  const { data: me } = useQuery({
    queryKey: ["me"],
    queryFn: async () => (await api.get("/me")).data.data as AccountProfile,
    enabled: Boolean(user),
    staleTime: 60_000,
  });
  const { data: couponConfig } = useQuery({
    queryKey: ["referral-config"],
    queryFn: async () => (await api.get("/referrals/config")).data.data as { referralProgramEnabled: boolean },
    enabled: Boolean(user),
    staleTime: 60_000,
    retry: false,
  });
  const { data: supplierStore } = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () =>
      ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    enabled: Boolean(user),
    staleTime: 30_000,
    retry: false,
  });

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

  useEffect(() => {
    if (!me || !user) return;
    const next: UserSummary = {
      ...user,
      name: me.name || user.name,
      email: me.email || user.email,
      role: me.role || user.role,
      mobile: me.mobile ?? user.mobile,
      mobileVerified: me.mobileVerified ?? user.mobileVerified,
      plan: me.plan ?? user.plan,
      planStatus: me.planStatus ?? user.planStatus,
      accessEntitled: me.accessEntitled ?? user.accessEntitled,
      requiresRecharge: me.requiresRecharge ?? user.requiresRecharge,
      enabledFeatures: me.enabledFeatures ?? user.enabledFeatures,
    };
    if (
      next.role === user.role &&
      next.name === user.name &&
      next.mobile === user.mobile &&
      next.mobileVerified === user.mobileVerified &&
      JSON.stringify(next.enabledFeatures || []) === JSON.stringify(user.enabledFeatures || [])
    ) {
      return;
    }
    updateUser(next);
  }, [me, user, updateUser]);

  const role = me?.role || user?.role;
  const planCode = (access?.plan || me?.plan || user?.plan || "").toUpperCase();
  const tutorialOnly = Boolean(
    !isStaff(role) && access?.accessEntitled && planCode.startsWith("TUTORIAL_"),
  );
  const seatOnly = !isStaff(role) && isStoreSeatOnly(access, supplierStore, role);

  useEffect(() => {
    markStoreSeatSession(seatOnly);
  }, [seatOnly]);

  const menu = useMemo(() => {
    const staffUser = isStaff(role);
    const supplierAccess =
      staffUser ||
      canAccessSupplierWorkspace(access, role, supplierStore) ||
      (!seatOnly && !tutorialOnly);
    // Show every seller tool in the menu; recharge / API gates enforce access.
    // Tutorial SKU is library-only — hide seller / stock / supplier tools.
    // Store seats inherit the owner plan: no Subscription, and only role-allowed supplier tools.
    const allow = (link: MenuLink) => {
      if (link.supplierOnly && !supplierAccess) return false;
      if (link.supplierOnly && link.storePermission && supplierStore && !staffUser) {
        if (!storeHasPermission(supplierStore, link.storePermission)) return false;
      }
      if (seatOnly) {
        return (
          link.supplierOnly ||
          link.to === "/dashboard" ||
          link.to === "/settings" ||
          link.to === "/settings/security" ||
          link.to === "/support"
        );
      }
      if (!tutorialOnly) return true;
      return (
        link.to === "/dashboard" ||
        link.to === "/tutorials" ||
        link.to === "/app-guide" ||
        link.to === "/subscription" ||
        link.to === "/transactions" ||
        link.to === "/settings" ||
        link.to === "/billing-address" ||
        link.to === "/referrals" ||
        link.to === "/support"
      );
    };

    const overview: MenuLink[] = [
      { to: "/dashboard", label: t("nav.dashboard"), icon: LayoutDashboard, feature: "dashboard" },
    ].filter(allow);

    const groups: MenuGroup[] = [
      {
        id: "seller-tools",
        label: t("nav.groupSellerTools"),
        icon: Wrench,
        links: [
          { to: "/trending", label: t("nav.trending"), icon: TrendingUp, feature: "trending" },
          { to: "/shoot", label: t("nav.shoot"), icon: Camera, feature: "shoot" },
          { to: "/products/analyze", label: t("nav.productAnalysis"), icon: Sparkles, feature: "analysis" },
          { to: "/analysis", label: t("nav.analysis"), icon: History, feature: "analysis" },
          { to: "/tools/labels", label: t("nav.labels"), icon: Scissors, feature: "labels" },
          { to: "/tools/meesho-calculator", label: t("nav.calculator"), icon: Calculator, feature: "meesho_calculator" },
          { to: "/extension", label: t("nav.extension"), icon: Chrome, feature: "extension" },
        ].filter(allow),
      },
      {
        id: "campaigns",
        label: t("nav.groupCampaigns"),
        icon: Megaphone,
        links: [
          { to: "/promo-campaigns", label: t("nav.promoCampaigns"), icon: Megaphone },
          { to: "/promo-campaigns/history", label: t("nav.campaignHistory"), icon: History },
          { to: "/promo-campaigns/payments", label: t("nav.campaignPayments"), icon: Receipt },
          { to: "/promo-campaigns/analytics", label: t("nav.campaignAnalytics"), icon: TrendingUp },
        ].filter(allow),
      },
      {
        id: "oms-inventory",
        label: t("nav.groupOmsInventory"),
        icon: ClipboardList,
        links: [
          { to: "/inventory", label: t("nav.inventory"), icon: Package, feature: "inventory" },
          { to: "/analytics/sales", label: "Sales analytics", icon: TrendingUp },
          { to: "/marketplaces", label: t("nav.marketplaces"), icon: Store },
          { to: "/orders", label: t("nav.orderManager"), icon: ClipboardList },
        ].filter(allow),
      },
      {
        id: "learn",
        label: t("nav.groupLearn"),
        icon: BookOpen,
        links: [
          { to: "/tutorials", label: t("nav.tutorials"), icon: GraduationCap, feature: "ecommerce_tutorials" },
          { to: "/app-guide", label: t("nav.appGuide"), icon: BookOpen, feature: "app_guide" },
        ].filter(allow),
      },
      {
        id: "live-stock",
        label: t("nav.groupLiveStock"),
        icon: Store,
        links: [
          { to: "/live-stock", label: t("nav.liveStock"), icon: Store, feature: "live_stock" },
          { to: "/live-stock/orders", label: t("nav.wholesaleOrders"), icon: ShoppingBag, feature: "live_stock" },
          { to: "/live-stock/receipts", label: t("nav.goodsReceipt"), icon: PackageCheck, feature: "live_stock" },
          { to: "/live-stock/bills", label: t("nav.buyerBills"), icon: Receipt, feature: "live_stock" },
        ].filter(allow),
      },
      {
        id: "supplier",
        label: t("nav.groupSupplier"),
        icon: Warehouse,
        links: [
          { to: "/supplier/store", label: t("nav.supplierStore"), icon: Warehouse, feature: "wholesale_supplier", supplierOnly: true, storePermission: "STORE_VIEW" },
          { to: "/supplier/inventory", label: t("nav.supplierInventory"), icon: Boxes, feature: "wholesale_supplier", supplierOnly: true, storePermission: "PRODUCT_READ" },
          { to: "/supplier/coupons", label: t("nav.supplierCoupons"), icon: TicketPercent, feature: "wholesale_supplier", supplierOnly: true, storePermission: "COUPON_MANAGE" },
          { to: "/supplier/orders", label: t("nav.supplierOrders"), icon: ClipboardList, feature: "wholesale_supplier", supplierOnly: true, storePermission: "ORDER_READ" },
          { to: "/supplier/bills", label: t("nav.supplierBills"), icon: Receipt, feature: "wholesale_supplier", supplierOnly: true, storePermission: "BILL_READ" },
          { to: "/supplier/khata", label: "Khata & Stock Book", icon: ClipboardList, feature: "wholesale_supplier", supplierOnly: true, storePermission: "KHATA_MANAGE" },
          { to: "/supplier/team", label: "Store team", icon: Users, feature: "wholesale_supplier", supplierOnly: true, storePermission: "TEAM_MANAGE" },
        ].filter(allow),
      },
      {
        id: "account",
        label: t("nav.groupAccount"),
        icon: CreditCard,
        links: [
          { to: "/subscription", label: t("nav.subscription"), icon: CreditCard, feature: "subscription" },
          ...(couponConfig?.referralProgramEnabled !== false
            ? [{ to: "/referrals", label: "Refer & Earn", icon: Gift }]
            : []),
          { to: "/transactions", label: t("nav.transactions"), icon: Receipt, feature: "transactions" },
          { to: "/billing-address", label: t("nav.billing"), icon: MapPin, feature: "billing_address" },
          { to: "/settings", label: t("nav.settings"), icon: Settings, feature: "settings" },
          { to: "/settings/security", label: t("nav.security"), icon: KeyRound, feature: "settings" },
          { to: "/settings/shopping-interests", label: "Shopping interests", icon: Sparkles, feature: "settings" },
          { to: "/support", label: t("nav.support"), icon: LifeBuoy },
        ].filter(allow),
      },
    ].filter((group) => group.links.length > 0);

    const staffLinks: MenuLink[] = [
      { to: "/admin/users", label: t("nav.users"), icon: Users },
      { to: "/admin/expiring-plans", label: "Expiring plans", icon: Receipt },
      { to: "/admin/access", label: t("nav.access"), icon: KeyRound },
      { to: "/admin/tips", label: t("nav.tipsAdmin"), icon: PlayCircle },
      { to: "/admin/promo-campaigns", label: t("nav.promoCampaignsAdmin"), icon: Megaphone },
      { to: "/admin/support-tickets", label: t("nav.supportTickets"), icon: Headphones },
      { to: "/admin/support-settings", label: t("nav.supportSettings"), icon: BookMarked, superAdminOnly: true },
      { to: "/admin/staff", label: t("nav.admin"), icon: Shield, superAdminOnly: true },
      { to: "/admin/site", label: t("nav.websiteSettings"), icon: Globe },
      { to: "/admin/coupons", label: "Coupons & Referrals", icon: TicketPercent },
      { to: "/admin/stores", label: "Supplier stores", icon: Warehouse },
      { to: "/admin/gst-multi-store", label: "GST multi-store", icon: Warehouse, superAdminOnly: true },
      { to: "/admin/billing", label: t("nav.trialPayment"), icon: Wallet },
      { to: "/admin/payments", label: t("nav.paymentLedger"), icon: Receipt },
      { to: "/admin/audit-logs", label: "Audit logs", icon: Shield },
      { to: "/admin/system-health", label: "System health", icon: Activity },
      { to: "/admin/cloud-cost", label: t("nav.cloudCost"), icon: Cloud, superAdminOnly: true },
      { to: "/admin/integrations", label: t("nav.integrations"), icon: Plug, superAdminOnly: true },
      { to: "/settings/email-templates", label: t("nav.emailTemplates"), icon: Mail },
    ];
    const staff = staffUser
      ? staffLinks.filter((link) => !link.superAdminOnly || isSuperAdmin(role))
      : [];

    return { overview, groups, staff };
  }, [role, access, t, tutorialOnly, couponConfig?.referralProgramEnabled, supplierStore, seatOnly]);

  async function signOut() {
    try {
      await api.post("/auth/logout", { refreshToken: localStorage.getItem("cs_refresh") });
    } catch {
      // still clear local session
    }
    logout();
    navigate("/login");
  }

  function toggleMenu() {
    if (typeof window !== "undefined" && window.matchMedia("(min-width: 768px)").matches) {
      setDesktopOpen((value) => !value);
      return;
    }
    setMobileOpen((value) => !value);
  }

  return (
    <div className="min-h-dvh bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      <div className="flex min-h-dvh">
        <aside
          className={`${desktopOpen ? "w-64" : "w-20"} sticky top-0 hidden h-dvh shrink-0 border-r border-slate-200 bg-white transition-all dark:border-slate-800 dark:bg-slate-900 md:flex md:flex-col`}
        >
          <div className="flex shrink-0 items-center gap-3 px-5 py-5">
            <img src="/logo.svg" alt="Catalog Studio" className="h-10 w-10 rounded-xl" />
            {desktopOpen && (
              <div>
                <p className="font-semibold">Catalog Studio</p>
                <p className="text-xs text-slate-500">{t("brand.workspace")}</p>
              </div>
            )}
          </div>
          <SidebarNav menu={menu} open={desktopOpen} role={role} locale={locale} pathname={location.pathname} />
          <div className="shrink-0 border-t border-slate-200 p-3 dark:border-slate-800">
            <button
              onClick={signOut}
              className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-sm text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              <LogOut size={18} className="shrink-0" />
              {desktopOpen && t("nav.logout")}
            </button>
          </div>
        </aside>

        {mobileOpen && (
          <div className="fixed inset-0 z-50 md:hidden" role="dialog" aria-modal="true" aria-label="Navigation menu">
            <button
              type="button"
              className="absolute inset-0 bg-slate-950/45"
              aria-label={t("common.closeMenu")}
              onClick={() => setMobileOpen(false)}
            />
            <aside className="absolute inset-y-0 left-0 flex w-[min(18rem,88vw)] flex-col bg-white shadow-2xl dark:bg-slate-900">
              <div className="flex shrink-0 items-center justify-between gap-3 border-b border-slate-200 px-4 py-4 dark:border-slate-800">
                <div className="flex min-w-0 items-center gap-3">
                  <img src="/logo.svg" alt="" className="h-9 w-9 shrink-0 rounded-xl" />
                  <div className="min-w-0">
                    <p className="truncate font-semibold">Catalog Studio</p>
                    <p className="truncate text-xs text-slate-500">{t("brand.workspace")}</p>
                  </div>
                </div>
                <button
                  type="button"
                  className="rounded-lg p-2 hover:bg-slate-100 dark:hover:bg-slate-800"
                  aria-label={t("common.closeMenu")}
                  onClick={() => setMobileOpen(false)}
                >
                  <X size={20} />
                </button>
              </div>
              <SidebarNav menu={menu} open role={role} locale={locale} pathname={location.pathname} />
              <div className="shrink-0 border-t border-slate-200 p-3 dark:border-slate-800">
                <button
                  onClick={signOut}
                  className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-sm text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
                >
                  <LogOut size={18} className="shrink-0" />
                  {t("nav.logout")}
                </button>
              </div>
            </aside>
          </div>
        )}

        <div className="flex min-w-0 flex-1 flex-col">
          <header className="sticky top-0 z-20 flex items-center justify-between gap-2 border-b border-slate-200 bg-white px-3 py-3 pt-[max(0.75rem,env(safe-area-inset-top))] dark:border-slate-800 dark:bg-slate-900 sm:px-4">
            <button
              type="button"
              className="shrink-0 rounded-lg p-2 hover:bg-slate-100 dark:hover:bg-slate-800"
              aria-label={mobileOpen ? t("common.closeMenu") : t("common.openMenu")}
              aria-expanded={mobileOpen}
              onClick={toggleMenu}
            >
              <Menu size={20} />
            </button>
            <div className="flex min-w-0 items-center gap-2 sm:gap-4">
              <NotificationBell enabled={Boolean(user)} />
              <LanguageSelect compact />
              <NavLink to="/" className="hidden text-sm text-slate-500 hover:text-teal-700 sm:inline">
                {t("header.website")}
              </NavLink>
              <div className="min-w-0 text-right">
                <p className="truncate text-sm font-medium max-w-[7.5rem] sm:max-w-[14rem]">{user?.name}</p>
                <p className="truncate text-xs text-slate-500 max-w-[7.5rem] sm:max-w-[14rem]">
                  {isStaff(role)
                    ? roleLabel(role, locale)
                    : seatOnly
                      ? storeSeatRoleLabel(supplierStore?.memberRole)
                      : access?.trialActive
                      ? t("header.trialLeft", { days: access.daysRemaining })
                      : access?.awaitingFirstPlan
                        ? t("header.choosePlan")
                        : access?.requiresRecharge
                          ? `${user?.plan || access?.plan || "Plan"} · Expired`
                          : t("header.plan", { plan: user?.plan || access?.plan || "FREE" })}
                </p>
              </div>
            </div>
          </header>
          <main className="flex-1 overflow-x-auto p-4 pb-[max(1rem,env(safe-area-inset-bottom))] md:p-8">
            {access?.trialActive && !seatOnly && (
              <div className="mb-4 rounded-2xl border border-teal-200 bg-teal-50 px-4 py-3 text-sm text-teal-900">
                {access.daysRemaining <= 0
                  ? t("trial.bannerToday", { plan: access.plan })
                  : t("trial.bannerDays", { plan: access.plan, days: access.daysRemaining })}{" "}
                {t("trial.rechargeAfter")}
              </div>
            )}
            {access?.awaitingFirstPlan && !seatOnly && (
              <div className="mb-4 rounded-2xl border border-teal-200 bg-teal-50 px-4 py-3 text-sm text-teal-950">
                Explore Live Stock, place store orders, request a paid campaign, and watch App guide videos now. Seller tools such as Shoot,
                Analysis, and labels unlock after you choose a plan.{" "}
                <NavLink to="/subscription" className="font-semibold text-teal-800 underline">
                  View plans
                </NavLink>
              </div>
            )}
            {access?.requiresRecharge && !access?.awaitingFirstPlan && !seatOnly && (
              <div className="mb-4 rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
                {access.accessReadable
                  ? "Your plan has ended. You can view store bills, orders, inventory, khata, and products, and download GST bill PDFs/Excel. Update, delete, and other actions stay locked until you recharge."
                  : t("recharge.banner", {
                      headline: access.rechargeHeadline,
                      email: access.registeredEmail,
                    })}
              </div>
            )}
            <Outlet />
          </main>
        </div>
      </div>
    </div>
  );
}

function pathMatches(pathname: string, to: string) {
  return pathname === to || pathname.startsWith(`${to}/`);
}

function SidebarNav({
  menu,
  open,
  role,
  locale,
  pathname,
}: {
  menu: { overview: MenuLink[]; groups: MenuGroup[]; staff: MenuLink[] };
  open: boolean;
  role?: string;
  locale: LocaleCode;
  pathname: string;
}) {
  return (
    <nav className="min-h-0 flex-1 space-y-1 overflow-y-auto overscroll-contain px-3 py-2 pb-[max(0.5rem,env(safe-area-inset-bottom))]">
      {menu.staff.length > 0 && (
        <>
          {open && (
            <p className="px-3 pt-1 text-[11px] font-semibold uppercase tracking-wide text-teal-700">
              {roleLabel(role, locale)}
            </p>
          )}
          {menu.staff.map((link) => (
            <SideLink key={link.to} link={link} open={open} />
          ))}
          <div className="my-2 border-t border-slate-200 dark:border-slate-800" />
        </>
      )}
      {menu.overview.map((link) => (
        <SideLink key={link.to} link={link} open={open} />
      ))}
      {menu.groups.map((group) => (
        <NavGroup key={group.id} group={group} open={open} pathname={pathname} />
      ))}
    </nav>
  );
}

function NavGroup({ group, open, pathname }: { group: MenuGroup; open: boolean; pathname: string }) {
  const active = group.links.some((link) => pathMatches(pathname, link.to));
  const [expanded, setExpanded] = useState(active);

  useEffect(() => {
    if (active) setExpanded(true);
  }, [active]);

  if (!open) {
    return (
      <div className="space-y-1">
        {group.links.map((link) => (
          <SideLink key={link.to} link={link} open={false} />
        ))}
      </div>
    );
  }

  return (
    <div className="pt-1">
      <button
        type="button"
        onClick={() => setExpanded((value) => !value)}
        aria-expanded={expanded}
        className={`flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-sm font-semibold ${
          active
            ? "bg-teal-50/70 text-teal-900 dark:bg-teal-900/30 dark:text-teal-100"
            : "text-slate-700 hover:bg-slate-100 dark:text-slate-200 dark:hover:bg-slate-800"
        }`}
      >
        <group.icon size={18} className="shrink-0" />
        <span className="min-w-0 flex-1 truncate">{group.label}</span>
        <ChevronDown size={16} className={`shrink-0 transition-transform ${expanded ? "rotate-180" : ""}`} />
      </button>
      {expanded && (
        <div className="mt-0.5 space-y-0.5 border-l border-slate-200 ml-4 pl-2 dark:border-slate-700">
          {group.links.map((link) => (
            <SideLink key={link.to} link={link} open nested />
          ))}
        </div>
      )}
    </div>
  );
}

function SideLink({
  link,
  open,
  nested = false,
}: {
  link: MenuLink;
  open: boolean;
  nested?: boolean;
}) {
  return (
    <NavLink
      to={link.to}
      end={link.to === "/dashboard" || link.to === "/live-stock" || link.to === "/supplier/store"}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-xl px-3 text-sm font-medium ${
          nested ? "py-2" : "py-2.5"
        } ${
          isActive
            ? "bg-teal-50 text-teal-800 dark:bg-teal-900/40 dark:text-teal-200"
            : "text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
        }`
      }
    >
      <link.icon size={nested ? 16 : 18} className="shrink-0" />
      {open && <span className="truncate">{link.label}</span>}
    </NavLink>
  );
}
