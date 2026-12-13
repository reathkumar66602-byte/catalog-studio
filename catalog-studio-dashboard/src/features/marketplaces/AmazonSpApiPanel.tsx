import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { ConnectionStatusBadge } from "./ConnectionStatusBadge";

type AmazonConnection = {
  id?: string | null;
  status: string;
  accountLabel?: string | null;
  clientIdMasked?: string | null;
  marketplaceId?: string | null;
  sellerId?: string | null;
  secretConfigured: boolean;
  refreshTokenConfigured: boolean;
  sandbox: boolean;
  syncEnabled?: boolean;
  syncNote?: string | null;
  oauthReady?: boolean;
};

export function AmazonSpApiPanel() {
  const qc = useQueryClient();
  const [params, setParams] = useSearchParams();
  const [clientId, setClientId] = useState("");
  const [clientSecret, setClientSecret] = useState("");
  const [refreshToken, setRefreshToken] = useState("");
  const [marketplaceId, setMarketplaceId] = useState("A21TJRUUN4KGV");
  const [sellerId, setSellerId] = useState("");
  const [accountLabel, setAccountLabel] = useState("Amazon main");
  const [sandbox, setSandbox] = useState(false);
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [message, setMessage] = useState("");

  const status = useQuery({
    queryKey: ["amazon-sp-api"],
    queryFn: async () => (await api.get("/marketplaces/amazon/sp-api")).data.data as AmazonConnection,
  });

  const oauthStart = useMutation({
    mutationFn: async () =>
      (await api.get("/marketplaces/amazon/oauth/start")).data.data as {
        oauthReady: boolean;
        authorizeUrl?: string | null;
        message?: string | null;
      },
    onSuccess: (data) => {
      if (data.authorizeUrl) {
        window.location.assign(data.authorizeUrl);
        return;
      }
      setMessage(data.message || "Amazon connect is not ready yet. Try again later.");
    },
  });

  const connect = useMutation({
    mutationFn: () =>
      api.post("/marketplaces/amazon/sp-api/connect", {
        clientId,
        clientSecret,
        refreshToken,
        marketplaceId: marketplaceId || undefined,
        sellerId: sellerId || undefined,
        accountLabel: accountLabel || undefined,
        sandbox,
      }),
    onSuccess: async () => {
      setMessage("Amazon connected. Orders and stock sync are ready.");
      setClientSecret("");
      setRefreshToken("");
      await qc.invalidateQueries({ queryKey: ["amazon-sp-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const disconnect = useMutation({
    mutationFn: () => api.delete("/marketplaces/amazon/sp-api"),
    onSuccess: async () => {
      setMessage("Amazon disconnected.");
      await qc.invalidateQueries({ queryKey: ["amazon-sp-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  useEffect(() => {
    const amazon = params.get("amazon");
    if (!amazon) return;
    if (amazon === "connected") {
      setMessage("Amazon Seller Central authorized.");
      void qc.invalidateQueries({ queryKey: ["amazon-sp-api"] });
      void qc.invalidateQueries({ queryKey: ["marketplaces"] });
    } else if (amazon === "error") {
      setMessage(`Amazon authorization failed (${params.get("reason") || "unknown"}). Try Connect with Amazon again.`);
    }
    const next = new URLSearchParams(params);
    next.delete("amazon");
    next.delete("reason");
    setParams(next, { replace: true });
  }, [params, qc, setParams]);

  const s = status.data;
  const connected = s?.status === "CONNECTED";
  const oauthReady = s?.oauthReady === true;

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 className="text-lg font-semibold">Amazon</h2>
        <ConnectionStatusBadge connected={!!connected} detail={connected && s?.sellerId ? `Seller ${s.sellerId}` : null} />
      </div>

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={oauthStart.isPending || !oauthReady}
          onClick={() => {
            setMessage("");
            oauthStart.mutate();
          }}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {oauthStart.isPending ? "Opening Amazon…" : "Connect with Amazon"}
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
        <button
          type="button"
          onClick={() => setShowAdvanced((v) => !v)}
          className="rounded-xl border border-slate-200 px-4 py-2 text-sm text-slate-600"
        >
          {showAdvanced ? "Hide advanced" : "Advanced"}
        </button>
      </div>

      {showAdvanced && (
        <>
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
              <span className="mb-1 block text-slate-500">Marketplace ID</span>
              <input
                value={marketplaceId}
                onChange={(e) => setMarketplaceId(e.target.value)}
                className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
              />
            </label>
            <label className="text-sm md:col-span-2">
              <span className="mb-1 block text-slate-500">Seller ID</span>
              <input
                value={sellerId}
                onChange={(e) => setSellerId(e.target.value)}
                placeholder="Seller Central → Account Info"
                className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
                autoComplete="off"
              />
            </label>
            <label className="text-sm md:col-span-2">
              <span className="mb-1 block text-slate-500">LWA Client ID</span>
              <input
                value={clientId}
                onChange={(e) => setClientId(e.target.value)}
                className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
                autoComplete="off"
              />
            </label>
            <label className="text-sm">
              <span className="mb-1 block text-slate-500">LWA Client Secret</span>
              <input
                type="password"
                value={clientSecret}
                onChange={(e) => setClientSecret(e.target.value)}
                className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
                autoComplete="new-password"
              />
            </label>
            <label className="text-sm">
              <span className="mb-1 block text-slate-500">Refresh Token</span>
              <input
                type="password"
                value={refreshToken}
                onChange={(e) => setRefreshToken(e.target.value)}
                className="w-full rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-700"
                autoComplete="new-password"
              />
            </label>
          </div>

          <label className="flex items-center gap-2 text-sm text-slate-600">
            <input type="checkbox" checked={sandbox} onChange={(e) => setSandbox(e.target.checked)} />
            Use sandbox endpoint
          </label>

          <button
            type="button"
            disabled={connect.isPending || !clientId.trim() || !clientSecret.trim() || !refreshToken.trim()}
            onClick={() => {
              setMessage("");
              connect.mutate();
            }}
            className="rounded-xl bg-slate-800 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
          >
            {connect.isPending ? "Saving…" : "Save credentials"}
          </button>
        </>
      )}

      {message && <p className="text-sm text-teal-800">{message}</p>}
      {(oauthStart.isError || connect.isError || disconnect.isError) && (
        <p className="text-sm text-red-600">
          {apiErrorMessage(oauthStart.error || connect.error || disconnect.error)}
        </p>
      )}
    </section>
  );
}
