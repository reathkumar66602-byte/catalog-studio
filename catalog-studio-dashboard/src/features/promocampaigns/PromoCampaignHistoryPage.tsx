import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { History } from "lucide-react";
import { promoCampaignApi } from "./api";

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function PromoCampaignHistoryPage() {
  const list = useQuery({
    queryKey: ["promo-campaigns"],
    queryFn: () => promoCampaignApi.listMine(),
  });

  const rows = (list.data || []).filter((row) =>
    ["COMPLETED", "FAILED", "CANCELLED", "REJECTED", "RUNNING", "SCHEDULED", "PAID"].includes(row.status),
  );

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex items-start gap-3">
        <div className="rounded-2xl bg-slate-100 p-3 text-slate-700">
          <History className="h-6 w-6" />
        </div>
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">Promotion history</h1>
          <p className="mt-1 text-sm text-slate-600">
            Past and in-flight promotions.{" "}
            <Link className="text-teal-700 underline" to="/promo-campaigns">
              Create new
            </Link>
          </p>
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
                  {row.channels.join(", ")} · audience {row.audienceBand} ·{" "}
                  {new Date(row.createdAt).toLocaleString()}
                </p>
              </div>
              <div className="text-right text-sm font-semibold">{inr(row.payableInr)}</div>
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
