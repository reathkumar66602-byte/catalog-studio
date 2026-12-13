import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { BarChart3 } from "lucide-react";
import { promoCampaignApi } from "./api";
import type { PromoCampaignAnalytics } from "./types";

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function Metric({ label, value }: { label: string; value: string | number }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4">
      <div className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</div>
      <div className="mt-2 text-2xl font-semibold text-slate-900">{value}</div>
    </div>
  );
}

export function PromoCampaignAnalyticsPage() {
  const analytics = useQuery({
    queryKey: ["promo-campaign-analytics"],
    queryFn: () => promoCampaignApi.analytics(),
  });
  const data = analytics.data as PromoCampaignAnalytics | undefined;

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex items-start gap-3">
        <div className="rounded-2xl bg-indigo-50 p-3 text-indigo-800">
          <BarChart3 className="h-6 w-6" />
        </div>
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">Promotion reports & analytics</h1>
          <p className="mt-1 text-sm text-slate-600">
            Delivery and spend summary for your promotions.{" "}
            <Link className="text-teal-700 underline" to="/promo-campaigns/history">
              History
            </Link>
          </p>
        </div>
      </div>

      {analytics.isLoading && <p className="text-sm text-slate-500">Loading…</p>}
      {data && (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Metric label="Total promotions" value={data.totalCampaigns} />
            <Metric label="Completed" value={data.completedCampaigns} />
            <Metric label="Running / scheduled" value={data.runningCampaigns} />
            <Metric label="Failed" value={data.failedCampaigns} />
            <Metric label="Spend" value={inr(data.totalSpendInr)} />
            <Metric label="Recipients targeted" value={data.recipientsTargeted} />
            <Metric label="Recipients sent" value={data.recipientsSent} />
            <Metric label="Delivery accepted" value={data.deliveryAccepted} />
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <section className="rounded-2xl border border-slate-200 bg-white p-4">
              <h2 className="font-semibold text-slate-900">By status</h2>
              <ul className="mt-3 space-y-2 text-sm">
                {Object.entries(data.campaignsByStatus || {}).map(([status, count]) => (
                  <li key={status} className="flex justify-between border-b border-slate-50 py-1">
                    <span className="text-slate-600">{status}</span>
                    <span className="font-medium">{count}</span>
                  </li>
                ))}
                {Object.keys(data.campaignsByStatus || {}).length === 0 && (
                  <li className="text-slate-500">No data yet</li>
                )}
              </ul>
            </section>
            <section className="rounded-2xl border border-slate-200 bg-white p-4">
              <h2 className="font-semibold text-slate-900">Deliveries by channel</h2>
              <ul className="mt-3 space-y-2 text-sm">
                {Object.entries(data.deliveriesByChannel || {}).map(([channel, count]) => (
                  <li key={channel} className="flex justify-between border-b border-slate-50 py-1">
                    <span className="text-slate-600">{channel}</span>
                    <span className="font-medium">{count}</span>
                  </li>
                ))}
              </ul>
              <p className="mt-3 text-xs text-slate-500">
                Accepted {data.deliveryAccepted} · Failed {data.deliveryFailed} · Partial recipients{" "}
                {data.recipientsPartial}
              </p>
            </section>
          </div>
        </>
      )}
    </div>
  );
}
