import { Link, useSearchParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { CheckCircle2, Loader2, XCircle } from "lucide-react";
import { promoCampaignApi } from "./api";

export function PromoCampaignPaymentResultPage() {
  const [params] = useSearchParams();
  const orderId = params.get("order_id") || "";

  const status = useQuery({
    queryKey: ["promo-payment-result", orderId],
    enabled: Boolean(orderId),
    refetchInterval: (q) => {
      const row = q.state.data;
      if (!row) return 2500;
      if (["PAID", "SCHEDULED", "RUNNING", "COMPLETED"].includes(row.status)) return false;
      if (["PAYMENT_EXPIRED", "CANCELLED", "REJECTED"].includes(row.status)) return false;
      return 2500;
    },
    queryFn: async () => {
      const list = await promoCampaignApi.listMine();
      const match = list.find((c) => c.payment?.orderId === orderId);
      if (!match) throw new Error("Payment not found yet");
      return promoCampaignApi.get(match.id);
    },
  });

  if (!orderId) {
    return (
      <div className="mx-auto max-w-lg rounded-2xl border bg-white p-8 text-center">
        <p>Missing payment reference.</p>
        <Link to="/promo-campaigns" className="text-teal-700 hover:underline">
          Back
        </Link>
      </div>
    );
  }

  const row = status.data;
  const paid = row && ["PAID", "SCHEDULED", "RUNNING", "COMPLETED"].includes(row.status);
  const failed = row && ["PAYMENT_EXPIRED", "CANCELLED"].includes(row.status);

  return (
    <div className="mx-auto max-w-lg space-y-4 rounded-2xl border bg-white p-8 text-center">
      {status.isLoading && !row ? (
        <>
          <Loader2 className="mx-auto h-10 w-10 animate-spin text-teal-700" />
          <h1 className="text-xl font-semibold">Confirming payment…</h1>
        </>
      ) : paid ? (
        <>
          <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-600" />
          <h1 className="text-xl font-semibold text-emerald-900">Payment received</h1>
          <p className="text-sm text-slate-600">Your promoted campaign will be lodged shortly ({row?.status}).</p>
          <Link to={`/promo-campaigns/${row?.id}`} className="font-medium text-teal-700 hover:underline">
            View campaign
          </Link>
        </>
      ) : failed ? (
        <>
          <XCircle className="mx-auto h-12 w-12 text-rose-600" />
          <h1 className="text-xl font-semibold">Payment not completed</h1>
          <Link to="/promo-campaigns" className="font-medium text-teal-700 hover:underline">
            Back to campaigns
          </Link>
        </>
      ) : (
        <>
          <Loader2 className="mx-auto h-10 w-10 animate-spin text-teal-700" />
          <h1 className="text-xl font-semibold">Waiting for Cashfree…</h1>
          <p className="text-sm text-slate-500">Status: {row?.status || "…"}</p>
        </>
      )}
    </div>
  );
}
