import { type FormEvent, useMemo, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronDown, RefreshCw, TriangleAlert } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";

type CloudCostDashboard = {
  enabled: boolean;
  status: string;
  message: string;
  currencyCode: string;
  billingAccountId: string;
  generatedAt: string;
  summary: {
    monthToDate: number;
    previousMonth: number;
    percentChange: number;
    annualBudget: number;
    periodSpendAgainstAnnual: number;
    remainingAgainstAnnual: number;
    forecastMonth: number;
  };
  projects: Array<{
    projectId: string;
    name: string;
    note?: string;
    cost: number;
    netCost: number;
  }>;
  services: Array<{
    service: string;
    cost: number;
    credits: number;
    netCost: number;
  }>;
  daily: Array<{ date: string; cost: number }>;
  budgets: Array<{
    id: string;
    displayName: string;
    periodLabel: string;
    amount: number;
    thresholds: number[];
    emailAlertsConfigured: boolean;
    pubsubConfigured: boolean;
    pubsubTopic?: string;
    projectIds: string[];
    creditTreatment: string;
  }>;
  resources: Array<{
    projectId: string;
    kind: string;
    name: string;
    detail: string;
  }>;
  exportStatus: {
    bigQueryConfigured: boolean;
    projectId: string;
    datasetId: string;
    tableId: string;
    tableReady: boolean;
    hint: string;
  };
  payments?: {
    totalBilledGross: number;
    totalBilledCredits: number;
    totalBilledTax: number;
    totalBilledNet: number;
    totalPaid: number;
    computedRemaining: number;
    amountDue: number;
  };
  invoices?: Array<{
    invoiceMonth: string;
    periodLabel: string;
    grossCost: number;
    tax: number;
    credits: number;
    netCost: number;
    currentMonth: boolean;
  }>;
  paymentRows?: Array<{
    id: number;
    paidOn: string;
    amount: number;
    currency: string;
    method: string;
    reference: string;
    notes: string;
    createdAt: string;
  }>;
  balance?: {
    remainingBalance: number;
    asOf?: string | null;
    notes?: string | null;
    updatedAt?: string | null;
    source: string;
  };
  budgetError?: string | null;
  wallet?: {
    currentMonthBill: number;
    totalBills: number;
    totalPaid: number;
    remainingBalance: number;
    amountDue: number;
  };
};

function inr(value: number | undefined | null, currency = "INR") {
  const n = Number(value || 0);
  return n.toLocaleString("en-IN", {
    style: "currency",
    currency,
    maximumFractionDigits: 2,
  });
}

function statusTone(status: string) {
  if (status === "OK") return "border-emerald-200 bg-emerald-50 text-emerald-800";
  if (status === "WAITING_FOR_EXPORT" || status === "PARTIAL") return "border-amber-200 bg-amber-50 text-amber-900";
  return "border-slate-200 bg-slate-50 text-slate-700";
}

function payable(net?: number, tax?: number) {
  return Number(net || 0) + Number(tax || 0);
}

export function CloudCostAdminPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const [payMsg, setPayMsg] = useState<string | null>(null);
  const [showPaymentForm, setShowPaymentForm] = useState(false);
  const [showDetails, setShowDetails] = useState(false);
  const forceRefresh = useRef(false);
  const { data, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ["admin-cloud-cost"],
    queryFn: async () => {
      const refresh = forceRefresh.current;
      forceRefresh.current = false;
      return (await api.get("/admin/cloud-cost", { params: refresh ? { refresh: true } : undefined })).data
        .data as CloudCostDashboard;
    },
    staleTime: 60_000,
    refetchInterval: 5 * 60 * 1000,
  });
  const addPayment = useMutation({
    mutationFn: (payload: Record<string, unknown>) => api.post("/admin/cloud-cost/payments", payload),
    onSuccess: () => {
      setPayMsg("Payment logged. Totals refreshed from GCP bills.");
      setShowPaymentForm(false);
      qc.invalidateQueries({ queryKey: ["admin-cloud-cost"] });
    },
  });
  const deletePayment = useMutation({
    mutationFn: (id: number) => api.delete(`/admin/cloud-cost/payments/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["admin-cloud-cost"] }),
  });

  const wallet = useMemo(() => {
    if (!data) return null;
    if (data.wallet) return data.wallet;
    const invoices = data.invoices || [];
    const current = invoices.filter((row) => row.currentMonth);
    const currentMonthBill = current.length
      ? current.reduce((sum, row) => sum + payable(row.netCost, row.tax), 0)
      : Number(data.summary.monthToDate || 0);
    const totalBills = invoices.length
      ? invoices.reduce((sum, row) => sum + payable(row.netCost, row.tax), 0)
      : Number(data.payments?.totalBilledNet || data.summary.monthToDate || 0);
    const totalPaid = Number(data.payments?.totalPaid || 0);
    return {
      currentMonthBill,
      totalBills,
      totalPaid,
      remainingBalance: totalPaid - totalBills,
      amountDue: Math.max(0, totalBills - totalPaid),
    };
  }, [data]);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <p className="text-slate-500">{t("admin.cloudCost.loading")}</p>
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {["This month's bill", "Total bills till now", "Total paid till date", "Remaining balance"].map((label) => (
            <div key={label} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <div className="text-xs font-medium uppercase tracking-wide text-slate-400">{label}</div>
              <div className="mt-3 h-8 w-28 animate-pulse rounded bg-slate-100" />
            </div>
          ))}
        </div>
      </div>
    );
  }
  if (error || !data || !wallet) {
    return <p className="text-red-600">{apiErrorMessage(error, t("admin.cloudCost.loadFail"))}</p>;
  }

  const dailyRows = (data.daily || []).map((day) => ({ date: day.date, cost: Number(day.cost || 0) }));
  const maxDaily = Math.max(...dailyRows.map((d) => d.cost), 1);
  const dailyTotal = dailyRows.reduce((sum, day) => sum + day.cost, 0);
  const remainingPositive = wallet.remainingBalance >= 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">{t("admin.cloudCost.title")}</h1>
          <p className="mt-1 max-w-3xl text-slate-500">
            Current GCP bills, lifetime spend, total paid till date, and remaining balance. Bills refresh from Google automatically.
          </p>
          <p className="mt-1 text-xs text-slate-400">
            Account {data.billingAccountId} · Updated {new Date(data.generatedAt).toLocaleString("en-IN")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            forceRefresh.current = true;
            refetch();
          }}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      {data.status !== "OK" && (
        <div className={`rounded-2xl border px-4 py-3 text-sm ${statusTone(data.status)}`}>
          <div className="font-semibold">{data.status.replaceAll("_", " ")}</div>
          <p className="mt-1 opacity-90">{data.message}</p>
          {!data.exportStatus.tableReady && (
            <p className="mt-2 flex items-start gap-2 text-xs opacity-90">
              <TriangleAlert className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <span>{data.exportStatus.hint}</span>
            </p>
          )}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="This month's bill"
          value={inr(wallet.currentMonthBill, data.currencyCode)}
          hint="Running GCP invoice for the current month"
        />
        <StatCard
          label="Total bills till now"
          value={inr(wallet.totalBills, data.currencyCode)}
          hint="All GCP invoices, including tax"
        />
        <StatCard
          label="Total paid till date"
          value={inr(wallet.totalPaid, data.currencyCode)}
          hint="Closed GCP invoices, or logged payments if higher"
        />
        <StatCard
          label={remainingPositive ? "Remaining balance" : "Amount due"}
          value={inr(remainingPositive ? wallet.remainingBalance : wallet.amountDue, data.currencyCode)}
          hint="Auto: total paid till date minus live GCP bills"
          accent
        />
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-slate-900">GCP bills</h2>
            <p className="mt-1 text-sm text-slate-500">
              Invoice totals are fetched from the Google Cloud billing export. Google does not publish payment receipts
              on a public API, so total paid till date uses closed invoices, or logged payments if those are higher.
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowPaymentForm((open) => !open)}
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            {showPaymentForm ? "Close payment form" : "Log a payment"}
          </button>
        </div>
        {payMsg ? <p className="mt-2 text-sm text-teal-700">{payMsg}</p> : null}
        {(addPayment.error || deletePayment.error) && (
          <p className="mt-2 text-sm text-red-600">
            {apiErrorMessage(addPayment.error || deletePayment.error, "Could not update GCP payments")}
          </p>
        )}

        {showPaymentForm && (
          <form
            className="mt-4 grid gap-3 rounded-xl border border-slate-100 bg-slate-50 p-4 sm:grid-cols-2"
            onSubmit={(event: FormEvent<HTMLFormElement>) => {
              event.preventDefault();
              setPayMsg(null);
              const f = new FormData(event.currentTarget);
              addPayment.mutate(
                {
                  paidOn: String(f.get("paidOn") || ""),
                  amount: Number(f.get("amount") || 0),
                  method: String(f.get("method") || "OTHER"),
                  reference: String(f.get("reference") || ""),
                  notes: String(f.get("notes") || ""),
                },
                { onSuccess: () => event.currentTarget.reset() }
              );
            }}
          >
            <label className="text-xs text-slate-600">
              Payment date
              <input name="paidOn" type="date" required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </label>
            <label className="text-xs text-slate-600">
              Amount (INR)
              <input name="amount" type="number" min="0.01" step="0.01" required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </label>
            <label className="text-xs text-slate-600">
              Method
              <select name="method" defaultValue="UPI" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
                <option value="UPI">UPI</option>
                <option value="CARD">Card</option>
                <option value="BANK">Bank transfer</option>
                <option value="NETBANKING">Net banking</option>
                <option value="OTHER">Other</option>
              </select>
            </label>
            <label className="text-xs text-slate-600">
              Receipt / reference
              <input name="reference" type="text" placeholder="UPI ref, invoice no." className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </label>
            <label className="block text-xs text-slate-600 sm:col-span-2">
              Notes
              <input name="notes" type="text" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </label>
            <button
              type="submit"
              disabled={addPayment.isPending}
              className="w-fit rounded-lg bg-teal-700 px-3 py-2 text-sm font-medium text-white hover:bg-teal-800 disabled:opacity-60"
            >
              {addPayment.isPending ? "Saving..." : "Save payment"}
            </button>
          </form>
        )}

        <div className="mt-5 overflow-x-auto">
          {(data.invoices || []).length === 0 ? (
            <p className="text-sm text-slate-500">Waiting for BigQuery billing export to publish invoice totals.</p>
          ) : (
            <table className="min-w-full text-left text-sm">
              <thead className="border-b border-slate-200 text-slate-500">
                <tr>
                  <th className="py-2 pr-4 font-medium">Period</th>
                  <th className="py-2 pr-4 font-medium">Bill</th>
                  <th className="py-2 font-medium">Status</th>
                </tr>
              </thead>
              <tbody>
                {[...(data.invoices || [])]
                  .sort((a, b) => Number(b.currentMonth) - Number(a.currentMonth) || String(b.invoiceMonth).localeCompare(String(a.invoiceMonth)))
                  .map((row) => (
                  <tr key={row.invoiceMonth || row.periodLabel} className="border-b border-slate-100">
                    <td className="py-2.5 pr-4 font-medium text-slate-800">{row.periodLabel}</td>
                    <td className="py-2.5 pr-4 tabular-nums">{inr(payable(row.netCost, row.tax), data.currencyCode)}</td>
                    <td className="py-2.5 text-slate-600">{row.currentMonth ? "Current month" : "Invoiced"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        {(data.paymentRows || []).length > 0 && (
          <div className="mt-6 overflow-x-auto">
            <h3 className="font-semibold text-slate-900">Payments logged</h3>
            <table className="mt-3 min-w-full text-left text-sm">
              <thead className="border-b border-slate-200 text-slate-500">
                <tr>
                  <th className="py-2 pr-4 font-medium">Date</th>
                  <th className="py-2 pr-4 font-medium">Amount</th>
                  <th className="py-2 pr-4 font-medium">Method</th>
                  <th className="py-2 pr-4 font-medium">Reference</th>
                  <th className="py-2 font-medium" />
                </tr>
              </thead>
              <tbody>
                {(data.paymentRows || []).map((row) => (
                  <tr key={row.id} className="border-b border-slate-100">
                    <td className="py-2.5 pr-4">{row.paidOn}</td>
                    <td className="py-2.5 pr-4 tabular-nums">{inr(row.amount, data.currencyCode)}</td>
                    <td className="py-2.5 pr-4">{row.method}</td>
                    <td className="py-2.5 pr-4">{row.reference || "—"}</td>
                    <td className="py-2.5 text-right">
                      <button
                        type="button"
                        className="text-xs font-medium text-red-600 hover:underline"
                        onClick={() => deletePayment.mutate(row.id)}
                      >
                        Remove
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-end justify-between gap-2">
          <h2 className="text-lg font-semibold text-slate-900">Daily spend this month</h2>
          {dailyRows.length > 0 ? (
            <p className="text-sm text-slate-500">
              {dailyRows.length} days · {inr(dailyTotal, data.currencyCode)} usage before invoice tax
            </p>
          ) : null}
        </div>
        {dailyRows.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">
            Daily rows are not in the export yet. This month&apos;s bill above is still the live GCP total.
          </p>
        ) : (
          <>
            <div className="mt-4 max-h-72 overflow-auto rounded-xl border border-slate-100">
              <table className="min-w-full text-left text-sm">
                <thead className="sticky top-0 border-b border-slate-200 bg-slate-50 text-slate-500">
                  <tr>
                    <th className="px-3 py-2 font-medium">Date</th>
                    <th className="px-3 py-2 font-medium">Spend</th>
                  </tr>
                </thead>
                <tbody>
                  {dailyRows.map((day) => (
                    <tr key={day.date} className="border-b border-slate-100">
                      <td className="px-3 py-2 text-slate-700">{day.date}</td>
                      <td className="px-3 py-2 tabular-nums font-medium text-slate-900">{inr(day.cost, data.currencyCode)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="mt-4 flex h-40 items-end gap-1 border-b border-slate-100 pb-1">
              {dailyRows.map((day) => {
                const barPx = Math.max(8, Math.round((day.cost / maxDaily) * 144));
                return (
                  <div key={day.date} className="group relative flex min-w-0 flex-1 flex-col items-center justify-end">
                    <div
                      className="w-full rounded-t bg-teal-600 transition group-hover:bg-teal-700"
                      style={{ height: `${barPx}px` }}
                      title={`${day.date}: ${inr(day.cost, data.currencyCode)}`}
                    />
                  </div>
                );
              })}
            </div>
            <div className="mt-3 flex justify-between text-xs text-slate-400">
              <span>{dailyRows[0]?.date}</span>
              <span>{dailyRows[dailyRows.length - 1]?.date}</span>
            </div>
          </>
        )}
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-lg font-semibold text-slate-900">Budgets and alerts</h2>
        {data.budgets.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">
            {data.budgetError
              ? `Could not load GCP budgets. ${data.budgetError}`
              : "No budgets are configured on this billing account."}
          </p>
        ) : (
          <div className="mt-4 grid gap-3">
            {data.budgets.map((budget) => (
              <div key={budget.id} className="rounded-xl border border-slate-100 bg-slate-50 px-4 py-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="font-semibold text-slate-900">{budget.displayName}</div>
                    <div className="text-xs text-slate-500">
                      {budget.periodLabel} · {inr(budget.amount, data.currencyCode)}
                    </div>
                  </div>
                  <div className="text-xs text-slate-600">
                    Alerts at {(budget.thresholds || []).map((threshold) => `${Math.round(threshold * 100)}%`).join(", ") || "—"}
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white shadow-sm">
        <button
          type="button"
          onClick={() => setShowDetails((open) => !open)}
          className="flex w-full items-center justify-between px-5 py-4 text-left"
        >
          <span className="font-semibold text-slate-900">Project, service, and resource details</span>
          <ChevronDown className={`h-4 w-4 text-slate-500 transition ${showDetails ? "rotate-180" : ""}`} />
        </button>
        {showDetails && (
          <div className="space-y-6 border-t border-slate-100 px-5 py-5">
            <div className="grid gap-4 lg:grid-cols-2">
              {data.projects.map((project) => (
                <article key={project.projectId} className="rounded-xl border border-slate-100 bg-slate-50 p-4">
                  <h3 className="font-semibold text-slate-900">{project.name}</h3>
                  <p className="text-xs text-slate-400">{project.projectId}</p>
                  <p className="mt-3 text-2xl font-semibold tabular-nums">{inr(project.cost, data.currencyCode)}</p>
                  <p className="text-sm text-slate-500">Net after credits: {inr(project.netCost, data.currencyCode)}</p>
                </article>
              ))}
            </div>
            <div className="overflow-x-auto">
              <h3 className="font-semibold text-slate-900">Usage by service</h3>
              {data.services.length === 0 ? (
                <p className="mt-2 text-sm text-slate-500">No service rows yet.</p>
              ) : (
                <table className="mt-3 min-w-full text-left text-sm">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-4 font-medium">Service</th>
                      <th className="py-2 pr-4 font-medium">Usage</th>
                      <th className="py-2 font-medium">Net</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.services.map((row) => (
                      <tr key={row.service} className="border-b border-slate-100">
                        <td className="py-2.5 pr-4 font-medium text-slate-800">{row.service}</td>
                        <td className="py-2.5 pr-4 tabular-nums">{inr(row.cost, data.currencyCode)}</td>
                        <td className="py-2.5 tabular-nums">{inr(row.netCost, data.currencyCode)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
            <div className="overflow-x-auto">
              <h3 className="font-semibold text-slate-900">Tracked resources</h3>
              <table className="mt-3 min-w-full text-left text-sm">
                <thead className="border-b border-slate-200 text-slate-500">
                  <tr>
                    <th className="py-2 pr-4 font-medium">Project</th>
                    <th className="py-2 pr-4 font-medium">Kind</th>
                    <th className="py-2 pr-4 font-medium">Name</th>
                    <th className="py-2 font-medium">Detail</th>
                  </tr>
                </thead>
                <tbody>
                  {data.resources.map((row) => (
                    <tr key={`${row.projectId}-${row.kind}-${row.name}`} className="border-b border-slate-100">
                      <td className="py-2.5 pr-4 text-slate-600">{row.projectId}</td>
                      <td className="py-2.5 pr-4 font-medium text-slate-800">{row.kind}</td>
                      <td className="py-2.5 pr-4">{row.name}</td>
                      <td className="py-2.5 text-slate-600">{row.detail}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </section>
    </div>
  );
}

function StatCard({
  label,
  value,
  hint,
  accent,
}: {
  label: string;
  value: string;
  hint: string;
  accent?: boolean;
}) {
  return (
    <div className={`rounded-2xl border p-4 shadow-sm ${accent ? "border-teal-200 bg-teal-50" : "border-slate-200 bg-white"}`}>
      <div className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</div>
      <div className="mt-2 text-2xl font-semibold tabular-nums text-slate-900">{value}</div>
      <div className="mt-1 text-xs text-slate-500">{hint}</div>
    </div>
  );
}
