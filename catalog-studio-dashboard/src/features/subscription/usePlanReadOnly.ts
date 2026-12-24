import { useQuery } from "@tanstack/react-query";
import { api } from "../../api/client";
import { useAuth } from "../../store/auth";
import type { SubscriptionStatus } from "../../types";
import { isStaff } from "../../routes/roles";

/** After a paid/trial plan ends, records stay visible but store actions stay locked. */
export function usePlanReadOnly() {
  const { user } = useAuth();
  const staff = isStaff(user?.role);
  const { data } = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
    enabled: Boolean(user) && !staff,
    staleTime: 30_000,
  });
  return Boolean(!staff && data?.requiresRecharge && data?.accessReadable && !data?.awaitingFirstPlan);
}
