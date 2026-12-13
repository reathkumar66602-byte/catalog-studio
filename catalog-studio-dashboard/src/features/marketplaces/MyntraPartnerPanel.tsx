import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import { ConnectionStatusBadge } from "./ConnectionStatusBadge";

type MyntraConnection = {
  id?: string | null;
  status: string;
  accountLabel?: string | null;
  appIdMasked?: string | null;
  locationId?: string | null;
  secretConfigured: boolean;
  syncNote?: string | null;
};

export function MyntraPartnerPanel() {
  const qc = useQueryClient();
  const [accountLabel, setAccountLabel] = useState("");
  const [merchantId, setMerchantId] = useState("");
  const [secretKey, setSecretKey] = useState("");
  const [warehouseId, setWarehouseId] = useState("");
  const [apiBaseUrl, setApiBaseUrl] = useState("https://apis.myntra.com");

  const status = useQuery({
    queryKey: ["myntra-partner-api"],
    queryFn: async () => (await api.get("/marketplaces/myntra/partner-api")).data.data as MyntraConnection,
  });

  const connect = useMutation({
    mutationFn: () =>
      api.post("/marketplaces/myntra/partner-api/connect", {
        accountLabel: accountLabel || undefined,
        merchantId,
        secretKey,
        warehouseId: warehouseId || undefined,
        apiBaseUrl: apiBaseUrl || undefined,
      }),
    onSuccess: async () => {
      setSecretKey("");
      await qc.invalidateQueries({ queryKey: ["myntra-partner-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const disconnect = useMutation({
    mutationFn: () => api.delete("/marketplaces/myntra/partner-api"),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["myntra-partner-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const connected = status.data?.status === "CONNECTED";

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 className="text-lg font-semibold">Myntra</h2>
        <ConnectionStatusBadge
          connected={!!connected}
          detail={connected && status.data?.appIdMasked ? `Merchant ${status.data.appIdMasked}` : null}
        />
      </div>

      <div className="grid gap-3 md:grid-cols-2">
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Account label</span>
          <input
            value={accountLabel}
            onChange={(e) => setAccountLabel(e.target.value)}
            placeholder="e.g. Shritaji Myntra"
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Merchant ID</span>
          <input
            value={merchantId}
            onChange={(e) => setMerchantId(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Secret Key</span>
          <input
            type="password"
            value={secretKey}
            onChange={(e) => setSecretKey(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
            autoComplete="new-password"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Warehouse ID</span>
          <input
            value={warehouseId}
            onChange={(e) => setWarehouseId(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
          />
        </label>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <input
          value={apiBaseUrl}
          onChange={(e) => setApiBaseUrl(e.target.value)}
          placeholder="API base URL"
          className="min-w-[220px] flex-1 rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700"
        />
        <button
          type="button"
          disabled={!merchantId.trim() || !secretKey.trim() || connect.isPending}
          onClick={() => connect.mutate()}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {connect.isPending ? "Saving…" : connected ? "Update credentials" : "Save Myntra credentials"}
        </button>
        {connected && (
          <button
            type="button"
            disabled={disconnect.isPending}
            onClick={() => disconnect.mutate()}
            className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
          >
            Disconnect
          </button>
        )}
      </div>
      {connect.isError && <p className="text-sm text-red-600">{apiErrorMessage(connect.error)}</p>}
    </section>
  );
}
