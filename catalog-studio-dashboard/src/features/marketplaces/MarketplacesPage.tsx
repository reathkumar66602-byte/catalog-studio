import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../../api/client";
import { isSuperAdmin } from "../../routes/roles";
import { useAuth } from "../../store/auth";
import { AmazonSpApiPanel } from "./AmazonSpApiPanel";
import { FlipkartSellerApiPanel } from "./FlipkartSellerApiPanel";
import { MeeshoPanelConnectPanel } from "./MeeshoPanelConnectPanel";
import { MyntraPartnerPanel } from "./MyntraPartnerPanel";
import { PlatformOmsPanel } from "./PlatformOmsPanel";
import { useI18n } from "../../i18n/LanguageProvider";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

export function MarketplacesPage() {
  const { t } = useI18n();
  const { user } = useAuth();
  const superAdmin = isSuperAdmin(user?.role);
  const planReadOnly = usePlanReadOnly();
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ["marketplaces"], queryFn: async () => (await api.get("/marketplaces")).data.data });
  const configure = useMutation({
    mutationFn: (name: string) => api.post(`/marketplaces/${name}/configure`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["marketplaces"] }),
  });

  return (
    <div className="space-y-6">
      {planReadOnly && <PlanReadOnlyBanner />}
      <div>
        <h1 className="text-2xl font-semibold">{t("marketplaces.title")}</h1>
      </div>

      {superAdmin && <PlatformOmsPanel />}

      <fieldset disabled={planReadOnly} className="space-y-6 disabled:opacity-90">
      <MeeshoPanelConnectPanel />
      <AmazonSpApiPanel />
      <FlipkartSellerApiPanel />
      <MyntraPartnerPanel />
      </fieldset>

      {(data || []).length > 0 && (
        <div className="grid gap-4 md:grid-cols-3">
          {(data || []).map((item: { marketplace: string; status: string }) => (
            <article key={item.marketplace} className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
              <div className="flex items-center justify-between gap-2">
                <h3 className="text-base font-semibold capitalize">{item.marketplace}</h3>
                <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${item.status === "CONNECTED" ? "bg-emerald-100 text-emerald-800" : "bg-slate-100 text-slate-600"}`}>
                  {item.status === "CONNECTED" ? t("marketplaces.connected") : t("marketplaces.notConnected")}
                </span>
              </div>
              {!planReadOnly && (
              <button onClick={() => configure.mutate(item.marketplace)} className="mt-4 w-full rounded-xl border border-slate-200 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
                {t("marketplaces.configure")}
              </button>
              )}
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
