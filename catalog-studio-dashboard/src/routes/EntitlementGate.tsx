import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/client";
import { useAuth } from "../store/auth";
import type { SubscriptionStatus } from "../types";
import { isStaff } from "./roles";
import {
  isStoreSeatOnly,
  markStoreSeatSession,
  type WholesaleStore,
} from "../features/wholesale/wholesale";

const ALLOWED_WHEN_LOCKED = [
  "/dashboard",
  "/subscription",
  "/settings",
  "/billing-address",
  "/transactions",
  "/app-guide",
  "/support",
  "/supplier/seat-pay",
];

const STORE_SEAT_ALLOWED = ["/dashboard", "/settings", "/support", "/supplier"];

export function EntitlementGate() {
  const { user } = useAuth();
  const location = useLocation();
  const staff = isStaff(user?.role);
  const { data, isLoading } = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
    enabled: Boolean(user) && !staff,
    staleTime: 30_000,
  });
  const { data: supplierStore, isLoading: storeLoading } = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () =>
      ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    enabled: Boolean(user) && !staff,
    staleTime: 30_000,
    retry: false,
  });

  const seatOnly = !staff && isStoreSeatOnly(data, supplierStore, user?.role);
  markStoreSeatSession(seatOnly);

  if (!user || staff) {
    return <Outlet />;
  }
  // Do not block the whole app on subscription — Live Stock / products can load in parallel.
  // Only redirect once we know recharge is required.
  if ((isLoading && !data) || (storeLoading && !supplierStore)) {
    return <Outlet />;
  }
  if (seatOnly) {
    if (location.pathname === "/subscription" || location.pathname.startsWith("/subscription/")) {
      return <Navigate to="/dashboard" replace />;
    }
    const allowed = STORE_SEAT_ALLOWED.some(
      (path) => location.pathname === path || location.pathname.startsWith(`${path}/`),
    );
    if (allowed) {
      return <Outlet />;
    }
    return <Navigate to="/dashboard" replace />;
  }
  if (!data?.requiresRecharge) {
    return <Outlet />;
  }
  const allowed = ALLOWED_WHEN_LOCKED.some(
    (path) => location.pathname === path || location.pathname.startsWith(`${path}/`),
  );
  if (allowed) {
    return <Outlet />;
  }
  return <Navigate to="/subscription" replace />;
}
