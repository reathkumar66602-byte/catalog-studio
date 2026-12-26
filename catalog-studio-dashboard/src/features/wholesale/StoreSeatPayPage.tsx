import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { openCashfreeCheckout } from "../subscription/cashfreeCheckout";

type SeatPayment = {
  orderId: string;
  storeNumber: number;
  extraSeats: number;
  baseAmountInr?: number | null;
  amountInr: number;
  couponCode?: string | null;
  discountAmount?: number | null;
  status: string;
  kind?: string;
  expiresAt: string;
  paymentSessionId?: string | null;
  cashfreeMode?: "sandbox" | "production";
};

function inr(value?: number | null) {
  return `₹${Number(value || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function StoreSeatPayPage() {
  const [params, setSearchParams] = useSearchParams();
  const orderId = (params.get("order_id") || "").trim();
  const qc = useQueryClient();
  const [error, setError] = useState("");
  const [couponCode, setCouponCode] = useState("");

  const payment = useQuery({
    queryKey: ["store-seat-payment", orderId],
    enabled: Boolean(orderId),
    queryFn: async () => (await api.get(`/store-seats/payments/${encodeURIComponent(orderId)}`)).data.data as SeatPayment,
  });

  useEffect(() => {
    if (payment.data?.couponCode) {
      setCouponCode(payment.data.couponCode);
    }
  }, [payment.data?.couponCode]);

  const payableOpen = Boolean(
    payment.data && payment.data.status !== "PAID" && payment.data.status !== "EXPIRED" && payment.data.status !== "CANCELLED",
  );

  const couponConfig = useQuery({
    queryKey: ["referral-config"],
    enabled: payableOpen,
    queryFn: async () => (await api.get("/referrals/config")).data.data as { checkoutCouponsEnabled: boolean },
    staleTime: 60_000,
    retry: false,
  });
  const showCoupons = couponConfig.data?.checkoutCouponsEnabled !== false;

  const myRewardCoupons = useQuery({
    queryKey: ["my-active-reward-coupons"],
    enabled: payableOpen && showCoupons,
    queryFn: async () =>
      (await api.get("/referrals/me/coupons")).data.data as {
        code: string;
        discountType: string;
        discountValue: number;
      }[],
    retry: false,
  });

  const baseAmount = Number(payment.data?.baseAmountInr ?? payment.data?.amountInr ?? 0);
  const couponPreview = useQuery({
    queryKey: ["seat-coupon-preview", orderId, couponCode.trim(), baseAmount],
    enabled: payableOpen && showCoupons && Boolean(couponCode.trim()) && baseAmount >= 1,
    queryFn: async () =>
      (
        await api.post("/referrals/me/coupons/quote", {
          code: couponCode.trim(),
          amount: baseAmount,
          orderRef: orderId,
        })
      ).data.data as {
        code: string;
        baseAmount: number;
        discountAmount: number;
        finalAmount: number;
        label: string;
      },
    retry: false,
  });

  const pay = useMutation({
    mutationFn: async () => {
      const payload = showCoupons && couponCode.trim() ? { couponCode: couponCode.trim() } : {};
      const started = (
        await api.post(`/store-seats/payments/${encodeURIComponent(orderId)}/checkout`, payload)
      ).data.data as SeatPayment;
      if (started.orderId && started.orderId !== orderId) {
        setSearchParams({ order_id: started.orderId }, { replace: true });
      }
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
            <div className="space-y-3">
              {payableOpen && showCoupons && (
                <div className="space-y-2 rounded-xl border border-slate-200 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-800/40">
                  <label className="block text-sm font-medium">
                    Referral reward coupon (optional)
                    <select
                      value={couponCode}
                      onChange={(e) => {
                        setCouponCode(e.target.value);
                        setError("");
                      }}
                      className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
                    >
                      <option value="">No coupon</option>
                      {(myRewardCoupons.data || []).map((rc) => (
                        <option key={rc.code} value={rc.code}>
                          ★ {rc.code} —{" "}
                          {rc.discountType === "PERCENT"
                            ? `${Number(rc.discountValue)}% off`
                            : `₹${Number(rc.discountValue)} off`}
                        </option>
                      ))}
                    </select>
                  </label>
                  <input
                    value={couponCode}
                    onChange={(e) => {
                      setCouponCode(e.target.value.toUpperCase());
                      setError("");
                    }}
                    placeholder="Or enter a reward coupon code (e.g. RW-XXXXXXXX)"
                    className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 font-mono text-xs uppercase dark:border-slate-700 dark:bg-slate-900"
                  />
                  {couponPreview.isError && (
                    <p className="text-xs text-red-600">{apiErrorMessage(couponPreview.error, "Invalid coupon code")}</p>
                  )}
                  {couponPreview.data && (
                    <div className="rounded-lg bg-white px-3 py-2 text-xs text-slate-700 dark:bg-slate-900 dark:text-slate-200">
                      <div className="flex justify-between">
                        <span>Quoted amount</span>
                        <span>{inr(couponPreview.data.baseAmount)}</span>
                      </div>
                      <div className="flex justify-between text-amber-700">
                        <span>Discount ({couponPreview.data.code})</span>
                        <span>−{inr(couponPreview.data.discountAmount)}</span>
                      </div>
                      <div className="mt-1 flex justify-between border-t border-slate-100 pt-1 font-semibold text-teal-800">
                        <span>Payable now</span>
                        <span>{inr(couponPreview.data.finalAmount)}</span>
                      </div>
                    </div>
                  )}
                </div>
              )}
              <button
                type="button"
                disabled={
                  pay.isPending ||
                  payment.data.status === "EXPIRED" ||
                  payment.data.status === "CANCELLED" ||
                  (Boolean(couponCode.trim()) && couponPreview.isError)
                }
                onClick={() => {
                  setError("");
                  pay.mutate();
                }}
                className="rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
              >
                {pay.isPending
                  ? "Opening payment…"
                  : `Pay ${inr(couponPreview.data?.finalAmount ?? payment.data.amountInr)}`}
              </button>
            </div>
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
