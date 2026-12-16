import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ChevronLeft, ChevronRight, History } from "lucide-react";
import { promoCampaignApi } from "./api";

const HISTORY_STATUSES = [
  "COMPLETED",
  "FAILED",
  "CANCELLED",
  "REJECTED",
  "RUNNING",
  "SCHEDULED",
  "PAID",
  "PENDING_APPROVAL",
  "APPROVED_AWAITING_PAYMENT",
  "PAYMENT_EXPIRED",
  "PAUSED",
];

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function PromoCampaignHistoryPage() {
  const [page, setPage] = useState(0);
  const pageSize = 20;

  const list = useQuery({
    queryKey: ["promo-campaigns-history", page, pageSize],
    queryFn: () => promoCampaignApi.listHistory({ page, size: pageSize, status: HISTORY_STATUSES }),
    placeholderData: (prev) => prev,
  });

  const rows = list.data?.content || [];
  const totalPages = list.data?.totalPages ?? 0;
  const totalElements = list.data?.totalElements ?? 0;

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex items-start gap-3">
        <div className="rounded-2xl bg-slate-100 p-3 text-slate-700">
          <History className="h-6 w-6" />
        </div>
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">Promotion history</h1>
        </div>
      </div>

      {list.isLoading && <p className="text-sm text-slate-500">Loading…</p>}
      {!list.isLoading && rows.length === 0 && (
        <p className="rounded-2xl border border-dashed border-slate-200 p-8 text-center text-sm text-slate-500">
          No promotion history yet.
        </p>
      )}

      <div className="space-y-3">
        {rows.map((row) => (
          <Link
            key={row.id}
            to={`/promo-campaigns/${row.id}`}
            className="block rounded-2xl border border-slate-200 bg-white p-4 hover:border-teal-300"
          >
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <div className="font-semibold text-slate-900">
                  {row.name || row.kind.replaceAll("_", " ")}
                </div>
                <div className="mt-1 text-xs font-medium text-slate-600">{row.status}</div>
                <p className="mt-1 line-clamp-2 text-sm text-slate-600">{row.description}</p>
                <p className="mt-2 text-xs text-slate-500">
                  {row.channels.join(", ")} · audience {row.audienceBand}
                  {row.audienceMode === "SELECTED" ? " · pick people" : ""} ·{" "}
                  {new Date(row.createdAt).toLocaleString()}
                </p>
              </div>
              <div className="text-right text-sm font-semibold">{inr(row.payableInr)}</div>
            </div>
          </Link>
        ))}
      </div>

      {totalPages > 1 && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4 text-sm">
          <p className="text-slate-500">
            {totalElements.toLocaleString("en-IN")} promotions · page {page + 1} of {totalPages}
          </p>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page <= 0 || list.isFetching}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="inline-flex items-center gap-1 rounded-xl border border-slate-200 px-3 py-1.5 disabled:opacity-40"
            >
              <ChevronLeft className="h-4 w-4" /> Prev
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages || list.isFetching}
              onClick={() => setPage((p) => p + 1)}
              className="inline-flex items-center gap-1 rounded-xl border border-slate-200 px-3 py-1.5 disabled:opacity-40"
            >
              Next <ChevronRight className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
