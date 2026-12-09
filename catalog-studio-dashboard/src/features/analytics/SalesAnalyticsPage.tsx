import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useState } from "react";
import { api } from "../../api/client";
import { ChannelBars, RevenueLineChart, formatInr } from "./chartPrimitives";

type SalesAnalytics = {
  days: number;
  revenue: number | string;
  unitsSold: number;
  orderCount: number;
  cancelledOrReturned: number;
  averageOrderValue?: number | string;
  returnCancelRate?: number;
  lowStockSkus?: number;
  dailyRevenue: { date: string; revenue: number | string; orders: number; units: number }[];
  byChannel: { name: string; revenue: number | string; orders: number; units: number }[];
  topSkus: { name: string; revenue: number | string; orders: number; units: number }[];
  byStatus: { name: string; revenue: number | string; orders: number; units: number }[];
  lowStock?: { sku: string; productName: string; available: number; onHand: number; reserved: number }[];
};

export function SalesAnalyticsPage() {
  const [days, setDays] = useState(30);
  const { data, isLoading, isError } = useQuery({
    queryKey: ["sales-analytics", days],
    queryFn: async () => (await api.get("/analytics/sales", { params: { days } })).data.data as SalesAnalytics,
  });

  const daily = (data?.dailyRevenue || []).map((p) => ({
    date: p.date,
    revenue: Number(p.revenue || 0),
    orders: p.orders,
  }));
  const channels = (data?.byChannel || []).map((r) => ({
    name: r.name,
    revenue: Number(r.revenue || 0),
    orders: r.orders,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">Sales analytics</h1>
          <p className="text-slate-500">
            Revenue, channel mix, returns, and low-stock SKUs from connected marketplace orders.
          </p>
        </div>
        <select
          value={days}
          onChange={(e) => setDays(Number(e.target.value))}
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        >
          <option value={7}>Last 7 days</option>
          <option value={30}>Last 30 days</option>
          <option value={45}>Last 45 days</option>
          <option value={90}>Last 90 days</option>
        </select>
      </div>

      {isError && (
        <p className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
          Could not load sales analytics. Sync orders from Order Manager, then retry.
        </p>
      )}

      {(data?.lowStockSkus || 0) > 0 && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
          <strong>{data?.lowStockSkus}</strong> SKUs at or below 10 available units.{" "}
          <Link to="/inventory" className="font-semibold text-teal-800">
            Open inventory
          </Link>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6">
        <Metric label="Revenue" value={isLoading ? "—" : formatInr(data?.revenue)} />
        <Metric label="Orders" value={isLoading ? "—" : String(data?.orderCount ?? 0)} />
        <Metric label="Units sold" value={isLoading ? "—" : String(data?.unitsSold ?? 0)} />
        <Metric label="Avg order value" value={isLoading ? "—" : formatInr(data?.averageOrderValue)} />
        <Metric
          label="Cancel / return rate"
          value={isLoading ? "—" : `${Number(data?.returnCancelRate || 0).toFixed(1)}%`}
        />
        <Metric label="Cancelled / returned" value={isLoading ? "—" : String(data?.cancelledOrReturned ?? 0)} />
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="mb-2 font-medium">Revenue trend</h2>
        <RevenueLineChart points={daily} />
      </section>

      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="mb-4 font-medium">By marketplace</h2>
          <ChannelBars rows={channels} />
        </section>
        <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="mb-4 font-medium">Top SKUs</h2>
          <ul className="space-y-2 text-sm">
            {(data?.topSkus || []).map((sku) => (
              <li
                key={sku.name}
                className="flex items-center justify-between rounded-xl bg-slate-50 px-3 py-2 dark:bg-slate-800/60"
              >
                <span className="font-medium">{sku.name}</span>
                <span className="text-slate-500">
                  {formatInr(sku.revenue)} · {sku.units} pcs
                </span>
              </li>
            ))}
            {!isLoading && (data?.topSkus || []).length === 0 && (
              <li className="text-slate-500">No SKU sales yet.</li>
            )}
          </ul>
        </section>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="mb-4 font-medium">Order status mix</h2>
          <ul className="space-y-2 text-sm">
            {(data?.byStatus || []).map((row) => (
              <li key={row.name} className="flex justify-between rounded-xl bg-slate-50 px-3 py-2 dark:bg-slate-800/60">
                <span>{row.name}</span>
                <span className="text-slate-500">{row.orders} orders</span>
              </li>
            ))}
          </ul>
        </section>
        <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="font-medium">Low stock</h2>
            <Link to="/inventory" className="text-sm text-teal-700">
              Manage stock
            </Link>
          </div>
          <ul className="space-y-2 text-sm">
            {(data?.lowStock || []).map((row) => (
              <li
                key={row.sku}
                className="flex items-center justify-between rounded-xl bg-amber-50 px-3 py-2 text-amber-950 dark:bg-amber-950/30 dark:text-amber-100"
              >
                <span>
                  <strong>{row.sku}</strong>
                  {row.productName ? ` · ${row.productName}` : ""}
                </span>
                <span>{row.available} available</span>
              </li>
            ))}
            {!isLoading && (data?.lowStock || []).length === 0 && (
              <li className="text-slate-500">No low-stock SKUs (threshold 10).</li>
            )}
          </ul>
        </section>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <p className="text-sm text-slate-500">{label}</p>
      <p className="mt-2 text-2xl font-semibold">{value}</p>
    </div>
  );
}
