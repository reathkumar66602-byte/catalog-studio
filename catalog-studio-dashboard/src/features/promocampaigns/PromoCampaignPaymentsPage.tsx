import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { Receipt } from "lucide-react";
import { api } from "../../api/client";
import { promoCampaignApi } from "./api";
import type { PromoPayment } from "./types";

type PaymentRow = {
  payment: PromoPayment;
  campaignId: string;
  campaignName?: string | null;
  campaignKind: string;
  campaignStatus: string;
};

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function openInvoice(paymentId: string) {
  const base = api.defaults.baseURL?.replace(/\/$/, "") || "/api/v1";
  const token = localStorage.getItem("cs_access");
  const url = `${base}/promo-campaigns/payments/${paymentId}/invoice`;
  void (async () => {
    const res = await fetch(url, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      credentials: "include",
    });
    const html = await res.text();
    const blob = new Blob([html], { type: "text/html" });
    window.open(URL.createObjectURL(blob), "_blank", "noopener,noreferrer");
  })();
}

export function PromoCampaignPaymentsPage() {
  const list = useQuery({
    queryKey: ["promo-campaign-payments"],
    queryFn: () => promoCampaignApi.listPayments(),
  });

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex items-start gap-3">
        <div className="rounded-2xl bg-emerald-50 p-3 text-emerald-800">
          <Receipt className="h-6 w-6" />
        </div>
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">Promotion payments & invoices</h1>
          <p className="mt-1 text-sm text-slate-600">
            Paid promotion receipts. Rejected paid promotions show refund status.
          </p>
        </div>
      </div>

      {list.isLoading && <p className="text-sm text-slate-500">Loading…</p>}
      {!list.isLoading && (list.data || []).length === 0 && (
        <p className="rounded-2xl border border-dashed border-slate-200 p-8 text-center text-sm text-slate-500">
          No paid promotion invoices yet.
        </p>
      )}

      <div className="space-y-3">
        {(list.data as PaymentRow[] | undefined)?.map((row) => (
          <div key={row.payment.id} className="rounded-2xl border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <div className="font-semibold text-slate-900">
                  {row.campaignName || row.campaignKind.replaceAll("_", " ")}
                </div>
                <p className="mt-1 text-xs text-slate-500">
                  Order {row.payment.orderId} · payment {row.payment.status} · promotion{" "}
                  {row.campaignStatus}
                </p>
                {row.payment.refundId && (
                  <p className="mt-1 text-xs text-emerald-700">
                    Refund {row.payment.refundStatus || row.payment.status}: {row.payment.refundId} ·{" "}
                    {inr(row.payment.refundAmountInr)}
                  </p>
                )}
                <p className="mt-1 text-xs text-slate-500">
                  Paid {row.payment.paidAt ? new Date(row.payment.paidAt).toLocaleString() : "—"}
                </p>
              </div>
              <div className="text-right">
                <div className="text-sm font-semibold">{inr(row.payment.amountInr)}</div>
                <div className="mt-2 flex flex-wrap justify-end gap-2">
                  <button
                    type="button"
                    className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white"
                    onClick={() => openInvoice(row.payment.id)}
                  >
                    View invoice
                  </button>
                  <Link
                    to={`/promo-campaigns/${row.campaignId}`}
                    className="rounded-lg border px-3 py-1.5 text-xs font-medium text-slate-700"
                  >
                    Open promotion
                  </Link>
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
