import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { openCashfreeCheckout } from "../subscription/cashfreeCheckout";

type SeatPayment = {
  orderId: string;
  storeNumber: number;
  extraSeats: number;
  amountInr: number;
  status: string;
  kind?: string;
  expiresAt: string;
  paymentSessionId?: string | null;
  cashfreeMode?: "sandbox" | "production";
};

export function StoreSeatPayPage() {
  const [params] = useSearchParams();
  const orderId = (params.get("order_id") || "").trim();
  const qc = useQueryClient();
  const [error, setError] = useState("");

  const payment = useQuery({
    queryKey: ["store-seat-payment", orderId],
    enabled: Boolean(orderId),
    queryFn: async () => (await api.get(`/store-seats/payments/${encodeURIComponent(orderId)}`)).data.data as SeatPayment,
  });

  const pay = useMutation({
    mutationFn: async () => {
      const started = (await api.post(`/store-seats/payments/${encodeURIComponent(orderId)}/checkout`)).data.data as SeatPayment;
      if (!started.paymentSessionId) {
        throw new Error("Payment session is missing");
      }
      await openCashfreeCheckout(started.paymentSessionId, started.cashfreeMode === "sandbox" ? "sandbox" : "production");
    },
    onError: (err) => setError(apiErrorMessage(err, "Could not start payment")),
  });

  const refresh = useMutation({
    mutationFn: async () =>
      (await api.post(`/store-seats/payments/${encodeURIComponent(orderId)}/refresh`)).data.data as SeatPayment,
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["store-seat-payment", orderId] });
      await qc.invalidateQueries({ queryKey: ["ws-supplier-team-quota"] });
    },
  });

  useEffect(() => {
    if (!orderId) return;
    refresh.mutate();
    // Confirm Cashfree return / webhook even if the owner only reloads this page.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [orderId]);

  const expiresLabel = useMemo(() => {
    if (!payment.data?.expiresAt) return "";
    return new Date(payment.data.expiresAt).toLocaleString("en-IN");
  }, [payment.data?.expiresAt]);

  if (!orderId) {
    return <p className="text-sm text-red-600">Payment link is missing the order id.</p>;
  }

  return (
    <div className="mx-auto max-w-lg space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
      <h1 className="text-2xl font-semibold">Extra staff seats</h1>
      {payment.isLoading && <p className="text-sm text-slate-500">Loading payment link…</p>}
      {payment.isError && <p className="text-sm text-red-600">{apiErrorMessage(payment.error)}</p>}
      {payment.data && (
        <>
          <p className="text-sm text-slate-600">
            Store #{payment.data.storeNumber} · {payment.data.extraSeats} extra seat(s) · ₹
            {Number(payment.data.amountInr).toLocaleString("en-IN")}
          </p>
          <p className="text-sm text-slate-500">Status: {payment.data.status}</p>
          <p className="text-sm text-slate-500">Link expires: {expiresLabel}</p>
          {payment.data.status === "PAID" ? (
            <p className="text-sm font-medium text-teal-800">
              {payment.data.kind === "ADDON"
                ? "Payment received. Extra seats from the earlier add-on payment are on your store."
                : "Payment received. Admin will add the extra users to your store."}
            </p>
          ) : (
            <button
              type="button"
              disabled={pay.isPending || payment.data.status === "EXPIRED"}
              onClick={() => {
                setError("");
                pay.mutate();
              }}
              className="rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
            >
              {pay.isPending ? "Opening payment…" : "Pay now"}
            </button>
          )}
          <button
            type="button"
            onClick={() => refresh.mutate()}
            className="ml-2 rounded-xl border px-4 py-2.5 text-sm font-semibold"
          >
            Refresh status
          </button>
        </>
      )}
      {error && <p className="text-sm text-red-600">{error}</p>}
      <div className="flex flex-wrap gap-3">
        <Link to="/supplier/team" className="inline-block text-sm font-medium text-teal-700 hover:underline">
          Back to store team
        </Link>
        <Link to="/subscription" className="inline-block text-sm font-medium text-teal-700 hover:underline">
          Back to subscription
        </Link>
      </div>
    </div>
  );
}
