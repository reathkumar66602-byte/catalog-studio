import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { api, apiErrorMessage } from "../../api/client";

type MyntraConnection = {
  id?: string | null;
  status: string;
  accountLabel?: string | null;
  appIdMasked?: string | null;
  locationId?: string | null;
  secretConfigured: boolean;
  syncNote?: string | null;
};

/**
 * Myntra PPMP partner track — per-seller encrypted Merchant ID / Secret Key connect
 * + MMIP onboarding checklist.
 */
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
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 className="text-lg font-semibold">Myntra (PPMP partner API)</h2>
          <p className="mt-1 text-sm text-slate-500">
            Save your Myntra MMIP <strong>Merchant ID</strong>, <strong>Secret Key</strong> (stored encrypted), and{" "}
            <strong>Warehouse ID</strong>. Live sync activates once Myntra issues credentials and{" "}
            <code>MYNTRA_OMS_ENABLED=true</code>.
          </p>
        </div>
        <span
          className={`rounded-full px-3 py-1 text-xs font-semibold ${
            connected ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-900"
          }`}
        >
          {connected ? "Connected (credentials saved)" : "Waiting on credentials"}
        </span>
      </div>

      {status.data?.syncNote && (
        <p className="rounded-xl bg-amber-50 px-3 py-2 text-xs text-amber-900">{status.data.syncNote}</p>
      )}

      {connected && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2 text-xs text-slate-700 dark:bg-slate-800/60 dark:text-slate-200">
          <span>
            Merchant: <strong>{status.data?.appIdMasked || "—"}</strong>
            {status.data?.locationId ? ` · Warehouse: ${status.data.locationId}` : ""}
            {status.data?.accountLabel ? ` · ${status.data.accountLabel}` : ""}
          </span>
          <button
            type="button"
            disabled={disconnect.isPending}
            onClick={() => disconnect.mutate()}
            className="font-semibold text-red-600 hover:underline disabled:opacity-60"
          >
            {disconnect.isPending ? "Disconnecting…" : "Disconnect"}
          </button>
        </div>
      )}

      <div className="grid gap-3 md:grid-cols-2">
        <input
          value={accountLabel}
          onChange={(e) => setAccountLabel(e.target.value)}
          placeholder="Account label (e.g. Shritaji Myntra)"
          className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          value={merchantId}
          onChange={(e) => setMerchantId(e.target.value)}
          placeholder="Merchant ID *"
          className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          type="password"
          value={secretKey}
          onChange={(e) => setSecretKey(e.target.value)}
          placeholder="Secret Key * (encrypted at rest)"
          className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          value={warehouseId}
          onChange={(e) => setWarehouseId(e.target.value)}
          placeholder="Warehouse ID / store code"
          className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <input
          value={apiBaseUrl}
          onChange={(e) => setApiBaseUrl(e.target.value)}
          placeholder="API base URL"
          className="min-w-[220px] flex-1 rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <button
          type="button"
          disabled={!merchantId.trim() || !secretKey.trim() || connect.isPending}
          onClick={() => connect.mutate()}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {connect.isPending ? "Saving…" : connected ? "Update credentials" : "Save Myntra credentials"}
        </button>
      </div>
      {connect.isError && <p className="text-sm text-red-600">{apiErrorMessage(connect.error)}</p>}

      <ol className="list-decimal space-y-1 pl-5 text-xs text-slate-500">
        <li>Complete Seller Information → Axis bank penny-drop → Warehouse → Brand on Myntra Partner Portal.</li>
        <li>
          Raise an OMS integration ticket on{" "}
          <a className="text-teal-700 underline" href="https://mmip.myntrainfo.com/" target="_blank" rel="noreferrer">
            mmip.myntrainfo.com
          </a>{" "}
          (ticket template in <code>docs/MYNTRA_OMS_TICKET_PASTE.txt</code>).
        </li>
        <li>Save the issued Merchant ID, Secret Key, and Warehouse ID above, then set <code>MYNTRA_OMS_ENABLED=true</code>.</li>
      </ol>
    </section>
  );
}
