import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";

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
      setMessage(data.message || "Amazon OAuth is not ready on the server.");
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
      setMessage("Amazon SP-API credentials saved. OMS can sync orders and stock with these LWA credentials.");
      setClientSecret("");
      setRefreshToken("");
      await qc.invalidateQueries({ queryKey: ["amazon-sp-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  const disconnect = useMutation({
    mutationFn: () => api.delete("/marketplaces/amazon/sp-api"),
    onSuccess: async () => {
      setMessage("Amazon SP-API disconnected.");
      await qc.invalidateQueries({ queryKey: ["amazon-sp-api"] });
      await qc.invalidateQueries({ queryKey: ["marketplaces"] });
    },
  });

  useEffect(() => {
    const amazon = params.get("amazon");
    if (!amazon) return;
    if (amazon === "connected") {
      setMessage("Amazon Seller Central authorized. OMS can sync orders and stock for this account.");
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
  const oauthReady = s?.oauthReady === true;

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div>
        <h2 className="text-lg font-semibold">Amazon SP-API (OMS)</h2>
        <p className="mt-1 text-sm text-slate-500">
          Connect your Amazon Seller Central account. Catalog Studio uses its approved SP-API app — you authorize once;
          we store your refresh token securely and sync orders/stock.
        </p>
      </div>

      {s && (
        <div className="rounded-xl bg-slate-50 px-3 py-2 text-xs text-slate-600 dark:bg-slate-800 dark:text-slate-300">
          Status: <strong>{s.status}</strong>
          {s.clientIdMasked ? ` · Client ${s.clientIdMasked}` : ""}
          {s.marketplaceId ? ` · Marketplace ${s.marketplaceId}` : ""}
          {s.sellerId ? ` · Seller ${s.sellerId}` : ""}
          {s.secretConfigured ? " · Secret saved" : ""}
          {s.refreshTokenConfigured ? " · Refresh token saved" : ""}
          {s.syncEnabled ? " · Sync on" : " · Sync off"}
          {s.sandbox ? " · Sandbox" : " · Production"}
          {oauthReady ? " · OAuth ready" : " · OAuth not ready"}
          {s.syncNote ? ` — ${s.syncNote}` : ""}
        </div>
      )}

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
        {s?.status === "CONNECTED" && (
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
          {showAdvanced ? "Hide advanced" : "Advanced: paste LWA credentials"}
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
                className="w-full rounded-lg border px-3 py-2"
              />
            </label>
            <label className="text-sm">
              <span className="mb-1 block text-slate-500">Marketplace ID (Amazon.in)</span>
              <input
                value={marketplaceId}
                onChange={(e) => setMarketplaceId(e.target.value)}
                className="w-full rounded-lg border px-3 py-2"
              />
            </label>
            <label className="text-sm md:col-span-2">
              <span className="mb-1 block text-slate-500">Seller ID (optional)</span>
              <input
                value={sellerId}
                onChange={(e) => setSellerId(e.target.value)}
                placeholder="Seller Central → Account Info"
                className="w-full rounded-lg border px-3 py-2"
                autoComplete="off"
              />
            </label>
            <label className="text-sm md:col-span-2">
              <span className="mb-1 block text-slate-500">LWA Client ID</span>
              <input
                value={clientId}
                onChange={(e) => setClientId(e.target.value)}
                className="w-full rounded-lg border px-3 py-2"
                autoComplete="off"
              />
            </label>
            <label className="text-sm">
              <span className="mb-1 block text-slate-500">LWA Client Secret</span>
              <input
                type="password"
                value={clientSecret}
                onChange={(e) => setClientSecret(e.target.value)}
                className="w-full rounded-lg border px-3 py-2"
                autoComplete="new-password"
              />
            </label>
            <label className="text-sm">
              <span className="mb-1 block text-slate-500">Refresh Token</span>
              <input
                type="password"
                value={refreshToken}
                onChange={(e) => setRefreshToken(e.target.value)}
                className="w-full rounded-lg border px-3 py-2"
                autoComplete="new-password"
              />
            </label>
          </div>

          <label className="flex items-center gap-2 text-sm text-slate-600">
            <input type="checkbox" checked={sandbox} onChange={(e) => setSandbox(e.target.checked)} />
            Sandbox API endpoint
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
            {connect.isPending ? "Saving…" : "Save Amazon SP-API credentials"}
          </button>
        </>
      )}

      {message && <p className="text-sm text-teal-800">{message}</p>}
      {(oauthStart.isError || connect.isError || disconnect.isError) && (
        <p className="text-sm text-red-600">
          {apiErrorMessage(oauthStart.error || connect.error || disconnect.error)}
        </p>
      )}

      <ol className="list-decimal space-y-1 pl-5 text-xs text-slate-500">
        <li>Sign in to Catalog Studio with your seller account.</li>
        <li>Click Connect with Amazon and allow Catalog Studio in Seller Central (India).</li>
        <li>
          Save your <strong>Seller ID</strong> (Merchant token from Seller Central → Account Info) — required for create /
          update / delete listings.
        </li>
        <li>Sync listings from Order Manager — Catalog Studio calls Amazon Listings Items (PUT/PATCH/DELETE) on production.</li>
        <li>Draft SP-API apps use Amazon&apos;s beta consent URL only for Allow; APIs stay production after authorize.</li>
      </ol>
    </section>
  );
}
