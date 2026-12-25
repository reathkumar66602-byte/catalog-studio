import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, apiErrorMessage } from "../../api/client";
import { AdminTableBar, SortHeader } from "./AdminTableBar";
import type { PageResult } from "./adminTypes";
import { cycleUnit, planTitle } from "../subscription/planDisplay";

type Category = "ALL" | "SELLER" | "STORE";

type ExpiringRow = {
  id: string;
  name: string;
  email: string;
  mobile?: string | null;
  plan: string;
  billingCycle: string;
  endDate: string;
  daysLeft: number;
  storeOwner: boolean;
  category: string;
  lastNotifiedAt?: string | null;
};

type NotifyResult = {
  sent: number;
  skipped: number;
  failed: number;
  message: string;
};

export function ExpiringPlansAdminPage() {
  const qc = useQueryClient();
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [category, setCategory] = useState<Category>("ALL");
  const [page, setPage] = useState(0);
  const [sort, setSort] = useState("endDate,asc");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebounced(query.trim());
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  const list = useQuery({
    queryKey: ["admin-expiring-plans", debounced, category, page, sort],
    queryFn: async () =>
      (
        await api.get("/admin/workspace/subscriptions/expiring", {
          params: { q: debounced, category, page, size: 20, sort },
        })
      ).data.data as PageResult<ExpiringRow>,
    retry: 1,
  });

  const notifyOne = useMutation({
    mutationFn: async (id: string) =>
      (await api.post(`/admin/workspace/subscriptions/expiring/${id}/notify`)).data.data as NotifyResult,
    onSuccess: async (result) => {
      setError("");
      setMessage(result.message);
      await qc.invalidateQueries({ queryKey: ["admin-expiring-plans"] });
    },
    onError: (err) => {
      setMessage("");
      setError(apiErrorMessage(err, "Could not send reminder"));
    },
  });

  const notifyPage = useMutation({
    mutationFn: async () =>
      (
        await api.post("/admin/workspace/subscriptions/expiring/notify-page", null, {
          params: { q: debounced, category, page, size: 20, sort },
        })
      ).data.data as NotifyResult,
    onSuccess: async (result) => {
      setError("");
      setMessage(result.message);
      await qc.invalidateQueries({ queryKey: ["admin-expiring-plans"] });
    },
    onError: (err) => {
      setMessage("");
      setError(apiErrorMessage(err, "Could not send reminders"));
    },
  });

  const rows = list.data?.content || [];
  const changeSort = (next: string) => {
    setSort(next);
    setPage(0);
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">Expiring plans</h1>
          <p className="text-sm text-slate-500">
            Monthly plans appear 15 days before expiry. Quarterly, half-yearly, and yearly plans appear 1 month
            before expiry. Remaining days are shown for each account.
          </p>
        </div>
        <button
          type="button"
          disabled={notifyPage.isPending || rows.length === 0}
          onClick={() => notifyPage.mutate()}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        >
          {notifyPage.isPending ? "Sending…" : "Notify this page"}
        </button>
      </div>

      <div className="flex flex-wrap gap-2">
        {(
          [
            ["ALL", "All users"],
            ["SELLER", "Normal users"],
            ["STORE", "Store users"],
          ] as const
        ).map(([value, label]) => (
          <button
            key={value}
            type="button"
            onClick={() => {
              setCategory(value);
              setPage(0);
            }}
            className={`rounded-full px-3 py-1.5 text-sm font-medium ${
              category === value ? "bg-teal-700 text-white" : "border border-slate-200 bg-white text-slate-700"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <AdminTableBar
        query={query}
        onQuery={setQuery}
        page={page}
        totalPages={list.data?.totalPages || 0}
        totalElements={list.data?.totalElements || 0}
        onPage={setPage}
        noun="expiring accounts"
      />

      {message && <p className="rounded-xl border border-teal-200 bg-teal-50 px-4 py-3 text-sm text-teal-900">{message}</p>}
      {error && <p className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
      {list.isError && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <p>{apiErrorMessage(list.error, "Could not load expiring plans. Please try again.")}</p>
          <button
            type="button"
            onClick={() => list.refetch()}
            className="rounded-lg border border-red-300 bg-white px-3 py-1.5 text-sm font-medium text-red-800"
          >
            Try again
          </button>
        </div>
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-slate-50 text-slate-500">
            <tr>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="User" field="name" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="Category" field="category" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="Plan" field="plan" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="Ends" field="endDate" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="Days left" field="daysLeft" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">
                <SortHeader label="Last notice" field="lastNotifiedAt" sort={sort} onSort={changeSort} />
              </th>
              <th className="px-4 py-3 font-medium">Action</th>
            </tr>
          </thead>
          <tbody>
            {list.isLoading && (
              <tr>
                <td className="px-4 py-6 text-slate-500" colSpan={7}>
                  Loading expiring plans…
                </td>
              </tr>
            )}
            {!list.isLoading && !list.isError && rows.length === 0 && (
              <tr>
                <td className="px-4 py-6 text-slate-500" colSpan={7}>
                  No paid plans are inside the reminder window.
                </td>
              </tr>
            )}
            {list.isError && (
              <tr>
                <td className="px-4 py-6 text-slate-500" colSpan={7}>
                  The expiring-plan list is unavailable right now.
                </td>
              </tr>
            )}
            {rows.map((row) => (
              <tr key={row.id} className="border-t border-slate-100">
                <td className="px-4 py-3">
                  <p className="font-medium text-slate-900">{row.name || "—"}</p>
                  <p className="text-slate-500">{row.email}</p>
                  {row.mobile && <p className="text-slate-400">{row.mobile}</p>}
                </td>
                <td className="px-4 py-3">{row.storeOwner ? "Store user" : "Normal user"}</td>
                <td className="px-4 py-3">
                  <p>{planTitle({ name: row.plan })}</p>
                  <p className="text-slate-500">{cycleUnit(row.billingCycle)}</p>
                </td>
                <td className="px-4 py-3">{row.endDate}</td>
                <td className="px-4 py-3 font-semibold">{row.daysLeft}</td>
                <td className="px-4 py-3 text-slate-500">
                  {row.lastNotifiedAt ? new Date(row.lastNotifiedAt).toLocaleString("en-IN") : "Not sent"}
                </td>
                <td className="px-4 py-3">
                  <button
                    type="button"
                    disabled={notifyOne.isPending}
                    onClick={() => notifyOne.mutate(row.id)}
                    className="rounded-lg border border-teal-700 px-3 py-1.5 text-sm font-medium text-teal-800 disabled:opacity-50"
                  >
                    Notify
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
