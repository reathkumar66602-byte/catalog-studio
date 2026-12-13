import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import { ConnectionStatusBadge } from "./ConnectionStatusBadge";

type SellerConnection = {
  id?: string | null;
  status: string;
  accountLabel?: string | null;
  appIdMasked?: string | null;
  locationId?: string | null;
  secretConfigured: boolean;
  syncNote?: string | null;
};

export function FlipkartSellerApiPanel() {
  const qc = useQueryClient();
  const [appId, setAppId] = useState("");
  const [appSecret, setAppSecret] = useState("");
  const [locationId, setLocationId] = useState("");
  const [accountLabel, setAccountLabel] = useState("Flipkart main");
  const [message, setMessage] = useState("");

  const status = useQuery({
    queryKey: ["flipkart-seller-api"],
    queryFn: async () => (await api.get("/marketplaces/flipkart/seller-api")).data.data as SellerConnection,
  });

  const connect = useMutation({
    mutationFn: () =>
      api.post("/marketplaces/flipkart/seller-api/connect", {
        appId,
        appSecret,
        locationId: locationId || undefined,
        accountLabel: accountLabel || undefined,
      }),
    onSuccess: async () => {
      setMessage("Flipkart credentials saved.");
      setAppSecret("");
      await qc.invalidateQueries({ queryKey: ["flipkart-seller-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const disconnect = useMutation({
    mutationFn: () => api.delete("/marketplaces/flipkart/seller-api"),
    onSuccess: async () => {
      setMessage("Flipkart disconnected.");
      await qc.invalidateQueries({ queryKey: ["flipkart-seller-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const s = status.data;
  const connected = s?.status === "CONNECTED";

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 className="text-lg font-semibold">Flipkart</h2>
        <ConnectionStatusBadge connected={!!connected} detail={connected && s?.appIdMasked ? `App ${s.appIdMasked}` : null} />
      </div>

      <div className="grid gap-3 md:grid-cols-2">
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Account label</span>
          <input
            value={accountLabel}
            onChange={(e) => setAccountLabel(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Location ID</span>
          <input
            value={locationId}
            onChange={(e) => setLocationId(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
            placeholder="Optional warehouse ID"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">App ID</span>
          <input
            value={appId}
            onChange={(e) => setAppId(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
            autoComplete="off"
          />
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">App Secret</span>
          <input
            type="password"
            value={appSecret}
            onChange={(e) => setAppSecret(e.target.value)}
            className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
            autoComplete="new-password"
          />
        </label>
      </div>

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={connect.isPending || !appId.trim() || !appSecret.trim()}
          onClick={() => {
            setMessage("");
            connect.mutate();
          }}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {connect.isPending ? "Saving…" : "Save Flipkart credentials"}
        </button>
        {connected && (
          <button
            type="button"
            disabled={disconnect.isPending}
            onClick={() => {
              setMessage("");
              disconnect.mutate();
            }}
            className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
          >
            Disconnect
          </button>
        )}
      </div>

      {message && <p className="text-sm text-teal-800">{message}</p>}
      {(connect.isError || disconnect.isError) && (
        <p className="text-sm text-red-600">{apiErrorMessage(connect.error || disconnect.error)}</p>
      )}
    </section>
  );
}
