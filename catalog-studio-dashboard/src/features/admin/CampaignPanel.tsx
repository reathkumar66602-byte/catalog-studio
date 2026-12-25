import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";

type CampaignCapabilities = {
  whatsappConfigured: boolean;
  whatsappMessage: string;
  emailEnabled: boolean;
  zohoCampaignsConfigured?: boolean;
  zohoCampaignsMessage?: string;
};

type CampaignRun = {
  id: string;
  campaignType: string;
  channel: string;
  promoCode?: string | null;
  maxPriorSends?: number | null;
  status: string;
  totalRecipients: number;
  sentCount: number;
  skippedCount: number;
  failedCount: number;
  pendingCount?: number;
  pauseReason?: string | null;
  createdAt: string;
  whatsappCapability?: string;
};

type PromoOption = {
  code: string;
  status: string;
  description?: string;
};

/** Empty string = no filter (all matching users). */
const PRIOR_SEND_OPTIONS: { value: string; label: string }[] = [
  { value: "", label: "Any prior sends (all matching)" },
  { value: "0", label: "Never sent before (0 times)" },
  { value: "1", label: "Sent at most 1 time (0 or 1)" },
  { value: "2", label: "Sent at most 2 times (0–2)" },
  { value: "3", label: "Sent at most 3 times (0–3)" },
];

export function CampaignPanel() {
  const qc = useQueryClient();
  const [campaignType, setCampaignType] = useState("TRIAL_EXPIRED");
  const [channel, setChannel] = useState("EMAIL");
  const [promoCode, setPromoCode] = useState("");
  const [maxPriorSends, setMaxPriorSends] = useState("0");
  const [tipVideoId, setTipVideoId] = useState("");
  const [message, setMessage] = useState("");

  const caps = useQuery({
    queryKey: ["admin-campaign-caps"],
    queryFn: async () => (await api.get("/admin/campaigns/capabilities")).data.data as CampaignCapabilities,
  });
  const runs = useQuery({
    queryKey: ["admin-campaign-runs"],
    queryFn: async () => (await api.get("/admin/campaigns/runs")).data.data as CampaignRun[],
  });
  const promos = useQuery({
    queryKey: ["admin-billing-promos-lite"],
    queryFn: async () => {
      try {
        const res = await api.get("/admin/billing/promos");
        return (res.data.data || []) as PromoOption[];
      } catch {
        return [] as PromoOption[];
      }
    },
  });
  const tipVideos = useQuery({
    queryKey: ["admin-tip-videos"],
    queryFn: async () => {
      try {
        const res = await api.get("/admin/tips");
        return (res.data.data || []) as { id: string; title: string }[];
      } catch {
        return [] as { id: string; title: string }[];
      }
    },
  });

  const trigger = useMutation({
    mutationFn: () =>
      api.post("/admin/campaigns/trigger", {
        campaignType,
        channel,
        promoCode: promoCode || undefined,
        maxPriorSends: maxPriorSends === "" ? undefined : Number(maxPriorSends),
        tipVideoId: tipVideoId || undefined,
      }),
    onSuccess: async (res) => {
      const run = res.data.data as CampaignRun;
      const filter =
        run.maxPriorSends == null ? "any prior sends" : `prior sends ≤ ${run.maxPriorSends}`;
      setMessage(
        `Queued ${run.campaignType} for ${run.totalRecipients} sellers (${run.channel}, ${filter}). Messages go out in batches.`,
      );
      await qc.invalidateQueries({ queryKey: ["admin-campaign-runs"] });
    },
  });

  const resumeRun = useMutation({
    mutationFn: (id: string) => api.post(`/admin/campaigns/runs/${id}/resume`),
    onSuccess: async () => {
      setMessage("Campaign resumed. Remaining recipients will continue in the next batches.");
      await qc.invalidateQueries({ queryKey: ["admin-campaign-runs"] });
    },
    onError: (err) => setMessage(apiErrorMessage(err)),
  });

  const retryFailed = useMutation({
    mutationFn: (id: string) => api.post(`/admin/campaigns/runs/${id}/retry-failed`),
    onSuccess: async () => {
      setMessage("Failed recipients re-queued. They will send again in the next batches.");
      await qc.invalidateQueries({ queryKey: ["admin-campaign-runs"] });
    },
    onError: (err) => setMessage(apiErrorMessage(err)),
  });

  const activePromos = (promos.data || []).filter((p) => (p.status || "").toUpperCase() === "ACTIVE");
  const actionBusy = resumeRun.isPending || retryFailed.isPending;

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5">
      <div>
        <h2 className="text-lg font-semibold">Campaigns & alerts</h2>
        <p className="mt-1 text-sm text-slate-500">
          Email a group of sellers. Edit the message under{" "}
          <Link to="/settings/email-templates" className="text-teal-700 underline">
            Email templates → Campaigns
          </Link>
          . Prior sends keeps people you already contacted off the list. Deactivated accounts are left out.
          If credits run out mid-campaign, the run pauses — top up Zoho/Meta, then Resume. Use Retry failed
          for one-off delivery errors.
        </p>
        {caps.data && caps.data.zohoCampaignsConfigured === false ? (
          <p className="mt-2 text-sm text-amber-700">
            {caps.data.zohoCampaignsMessage ||
              "Zoho Campaigns is not connected yet. Campaign email will pause until the Campaigns keys are added."}
          </p>
        ) : null}
        {caps.data?.zohoCampaignsConfigured ? (
          <p className="mt-2 text-sm text-teal-800">Campaign email sends through Zoho Campaigns.</p>
        ) : null}
      </div>
      <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Audience</span>
          <select
            value={campaignType}
            onChange={(e) => setCampaignType(e.target.value)}
            className="w-full rounded-lg border px-2 py-2"
          >
            <option value="NO_PURCHASE">No paid purchase yet</option>
            <option value="TRIAL_EXPIRED">Trial expired</option>
            <option value="EXPIRING_SOON">Paid plan ends in 5/4/3/1/0 days</option>
            <option value="PAID_ACTIVE">Paid active subscribers</option>
            <option value="TRIAL_ACTIVE">Trial active users</option>
          </select>
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Channel</span>
          <select value={channel} onChange={(e) => setChannel(e.target.value)} className="w-full rounded-lg border px-2 py-2">
            <option value="EMAIL">Email</option>
            {caps.data?.whatsappConfigured && <option value="WHATSAPP">WhatsApp</option>}
            {caps.data?.whatsappConfigured && <option value="BOTH">Email + WhatsApp</option>}
          </select>
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Prior sends filter</span>
          <select
            value={maxPriorSends}
            onChange={(e) => setMaxPriorSends(e.target.value)}
            className="w-full rounded-lg border px-2 py-2"
          >
            {PRIOR_SEND_OPTIONS.map((opt) => (
              <option key={opt.value || "any"} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Promo / coupon (optional)</span>
          <select value={promoCode} onChange={(e) => setPromoCode(e.target.value)} className="w-full rounded-lg border px-2 py-2">
            <option value="">No promo</option>
            {activePromos.map((p) => (
              <option key={p.code} value={p.code}>
                {p.code}
              </option>
            ))}
          </select>
        </label>
        <label className="text-sm">
          <span className="mb-1 block text-slate-500">Tip video (optional)</span>
          <select
            value={tipVideoId}
            onChange={(e) => setTipVideoId(e.target.value)}
            className="w-full rounded-lg border px-2 py-2"
          >
            <option value="">No tip video link</option>
            {(tipVideos.data || []).map((v) => (
              <option key={v.id} value={v.id}>
                {v.title}
              </option>
            ))}
          </select>
        </label>
        <div className="flex items-end">
          <button
            type="button"
            disabled={
              trigger.isPending ||
              ((channel === "EMAIL" || channel === "BOTH") && caps.data?.zohoCampaignsConfigured === false)
            }
            onClick={() => {
              setMessage("");
              trigger.mutate();
            }}
            className="w-full rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
          >
            {trigger.isPending ? "Queuing…" : "Trigger campaign"}
          </button>
        </div>
      </div>
      {message && <p className="text-sm text-teal-800">{message}</p>}
      {trigger.isError && <p className="text-sm text-red-600">{apiErrorMessage(trigger.error)}</p>}
      {(runs.data || []).length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[860px] text-left text-xs">
            <thead className="text-slate-500">
              <tr>
                <th className="py-2">Type</th>
                <th>Channel</th>
                <th>Prior ≤</th>
                <th>Promo</th>
                <th>Status</th>
                <th>Recipients</th>
                <th>Sent / skip / fail / pending</th>
                <th>Created</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {(runs.data || []).slice(0, 8).map((run) => (
                <tr key={run.id} className="border-t align-top">
                  <td className="py-2 font-medium">{run.campaignType}</td>
                  <td>{run.channel}</td>
                  <td>{run.maxPriorSends == null ? "any" : run.maxPriorSends}</td>
                  <td>{run.promoCode || "—"}</td>
                  <td>
                    <div>{run.status}</div>
                    {run.status === "PAUSED" && run.pauseReason ? (
                      <div className="mt-1 max-w-[180px] text-[11px] leading-snug text-amber-700">
                        {run.pauseReason}
                      </div>
                    ) : null}
                  </td>
                  <td>{run.totalRecipients}</td>
                  <td>
                    {run.sentCount} / {run.skippedCount} / {run.failedCount} / {run.pendingCount ?? "—"}
                  </td>
                  <td>{new Date(run.createdAt).toLocaleString()}</td>
                  <td className="space-y-1 py-2">
                    {run.status === "PAUSED" && (
                      <button
                        type="button"
                        disabled={actionBusy}
                        onClick={() => {
                          setMessage("");
                          resumeRun.mutate(run.id);
                        }}
                        className="block rounded-lg bg-amber-600 px-2 py-1 font-semibold text-white disabled:opacity-60"
                      >
                        Resume
                      </button>
                    )}
                    {run.failedCount > 0 && (
                      <button
                        type="button"
                        disabled={actionBusy}
                        onClick={() => {
                          setMessage("");
                          retryFailed.mutate(run.id);
                        }}
                        className="block rounded-lg border border-slate-300 px-2 py-1 font-semibold text-slate-700 disabled:opacity-60"
                      >
                        Retry failed
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
