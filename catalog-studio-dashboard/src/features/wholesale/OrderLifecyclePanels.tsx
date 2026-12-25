import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import {
  canBuyerPay,
  canBuyerRequestReturn,
  formatDateTime,
  formatInr,
  type BankDetails,
  type WholesaleOrder,
} from "./wholesale";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

const fieldClass =
  "w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-teal-600 dark:border-slate-700 dark:bg-slate-950";

function BankBlock({ title, bank }: { title: string; bank?: BankDetails | null }) {
  if (!bank) return null;
  return (
    <div className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-800">
      <p className="mb-1 font-semibold text-slate-700 dark:text-slate-200">{title}</p>
      <p>{bank.accountName}</p>
      <p className="font-mono">{bank.accountNumber}{bank.masked ? " (masked)" : ""}</p>
      <p>
        {bank.bankName} · IFSC {bank.ifsc}
        {bank.branch ? ` · ${bank.branch}` : ""}
      </p>
    </div>
  );
}

function Timeline({ order }: { order: WholesaleOrder }) {
  if (!order.timeline?.length) return null;
  return (
    <ol className="space-y-1 rounded-xl border border-slate-100 bg-white px-3 py-2 text-xs dark:border-slate-800 dark:bg-slate-950">
      {order.timeline.map((item) => (
        <li key={item.id} className="flex flex-wrap justify-between gap-2">
          <span>
            <span className="font-semibold">{item.toStatus}</span>
            {item.note ? ` — ${item.note}` : ""}
          </span>
          <span className="text-slate-500">{formatDateTime(item.at)}</span>
        </li>
      ))}
    </ol>
  );
}

export function BuyerOrderLifecyclePanel({ order }: { order: WholesaleOrder }) {
  const planReadOnly = usePlanReadOnly();
  const qc = useQueryClient();
  const refresh = async () => {
    await qc.invalidateQueries({ queryKey: ["ws-buyer-orders"] });
  };

  const [called, setCalled] = useState(false);
  const [payNote, setPayNote] = useState("");
  const [receipt, setReceipt] = useState<File | null>(null);

  const [returnType, setReturnType] = useState<"RETURN" | "EXCHANGE" | "CANCEL">("RETURN");
  const [reason, setReason] = useState("");
  const [bank, setBank] = useState({
    bankAccountName: "",
    bankAccountNumber: "",
    bankName: "",
    bankIfsc: "",
    bankBranch: "",
  });
  const [otpChallengeId, setOtpChallengeId] = useState<string | null>(null);
  const [otpCode, setOtpCode] = useState("");
  const [otpHint, setOtpHint] = useState("");
  const [returnCourier, setReturnCourier] = useState({ courierName: "", trackingNumber: "", trackingUrl: "" });

  const pay = useMutation({
    mutationFn: async () => {
      const body = new FormData();
      body.append("calledSupplierConfirmed", String(called));
      body.append("paymentConfirmationNote", payNote.trim());
      if (receipt) body.append("receipt", receipt);
      return api.post(`/wholesale/buyer/orders/${order.id}/payment`, body);
    },
    onSuccess: refresh,
  });

  const otp = useMutation({
    mutationFn: async () =>
      (
        await api.post(`/wholesale/buyer/orders/${order.id}/refund-bank/otp`, {
          ...bank,
          bankIfsc: bank.bankIfsc.toUpperCase(),
        })
      ).data.data as { challengeId: string; emailMasked?: string },
    onSuccess: (data) => {
      setOtpChallengeId(data.challengeId);
      setOtpHint(`OTP sent to ${data.emailMasked || "your email"}`);
    },
  });

  const requestReturn = useMutation({
    mutationFn: async () =>
      api.post(`/wholesale/buyer/orders/${order.id}/return`, {
        type: returnType,
        reason,
        ...bank,
        bankIfsc: bank.bankIfsc.toUpperCase(),
        otpChallengeId,
        otpCode,
      }),
    onSuccess: refresh,
  });

  const shipReturn = useMutation({
    mutationFn: async () => api.post(`/wholesale/buyer/orders/${order.id}/return/ship`, returnCourier),
    onSuccess: refresh,
  });

  const error =
    pay.error || otp.error || requestReturn.error || shipReturn.error;

  return (
    <div className="space-y-3 border-t border-slate-100 pt-3 dark:border-slate-800">
      {order.estimatedDispatchAt && (
        <p className="text-sm text-teal-800 dark:text-teal-300">
          Estimated dispatch: <strong>{formatDateTime(order.estimatedDispatchAt)}</strong>
        </p>
      )}
      <BankBlock title="Pay to supplier bank (from invoice)" bank={order.supplierBank} />
      {order.outboundShipment?.trackingNumber && (
        <p className="text-sm">
          Dispatched via <strong>{order.outboundShipment.courierName}</strong> · Tracking{" "}
          <strong>{order.outboundShipment.trackingNumber}</strong>
          {order.outboundShipment.trackingUrl ? (
            <>
              {" "}
              ·{" "}
              <a className="text-teal-700 underline" href={order.outboundShipment.trackingUrl} target="_blank" rel="noreferrer">
                Track
              </a>
            </>
          ) : null}
        </p>
      )}
      {order.exchangeShipment?.trackingNumber && (
        <p className="text-sm">
          Exchange shipped via <strong>{order.exchangeShipment.courierName}</strong> ·{" "}
          <strong>{order.exchangeShipment.trackingNumber}</strong>
        </p>
      )}
      {order.refundBank && <BankBlock title="Your refund bank" bank={order.refundBank} />}
      {order.refundInitiatedAt && !order.refundedAt && (
        <p className="rounded-lg bg-fuchsia-50 px-3 py-2 text-sm text-fuchsia-900">Refund initiated — awaiting supplier transfer.</p>
      )}
      {order.refundedAt && (
        <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-900">Refunded {formatDateTime(order.refundedAt)}</p>
      )}
      {order.productCheckResult && (
        <p className="text-sm">
          Product check: <strong>{order.productCheckResult}</strong>
          {order.productCheckNote ? ` — ${order.productCheckNote}` : ""}
        </p>
      )}

      {!planReadOnly && canBuyerPay(order.status) && (
        <div className="space-y-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm dark:border-amber-900 dark:bg-amber-950/30">
          <p className="font-semibold text-amber-950 dark:text-amber-100">Before payment</p>
          <p className="text-xs text-amber-900 dark:text-amber-200">
            Call the supplier, confirm the payment source (UPI / NEFT / cash), then pay to the invoice bank account and upload the receipt.
          </p>
          <label className="flex items-start gap-2 text-xs">
            <input type="checkbox" checked={called} onChange={(e) => setCalled(e.target.checked)} className="mt-0.5" />
            I called the supplier and confirmed the payment source
          </label>
          <textarea
            className={fieldClass}
            rows={2}
            placeholder="Payment source note (required)"
            value={payNote}
            onChange={(e) => setPayNote(e.target.value)}
          />
          <input type="file" accept="image/*,application/pdf" onChange={(e) => setReceipt(e.target.files?.[0] || null)} />
          <button
            type="button"
            disabled={pay.isPending || !called || !payNote.trim()}
            onClick={() => pay.mutate()}
            className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
          >
            {pay.isPending ? "Submitting..." : "Upload receipt & mark processing"}
          </button>
        </div>
      )}

      {!planReadOnly && canBuyerRequestReturn(order.status) && (
        <div className="space-y-2 rounded-xl border border-orange-200 bg-orange-50 p-3 text-sm dark:border-orange-900 dark:bg-orange-950/20">
          <p className="font-semibold">Return / exchange / cancel after dispatch</p>
          <p className="text-xs text-slate-600">Add refund bank details (OTP required). Supplier uses these when initiating refund.</p>
          <select className={fieldClass} value={returnType} onChange={(e) => setReturnType(e.target.value as typeof returnType)}>
            <option value="RETURN">Return & refund</option>
            <option value="EXCHANGE">Exchange</option>
            <option value="CANCEL">Cancel after dispatch (return parcel)</option>
          </select>
          <textarea className={fieldClass} rows={2} placeholder="Reason" value={reason} onChange={(e) => setReason(e.target.value)} />
          <div className="grid gap-2 sm:grid-cols-2">
            <input className={fieldClass} placeholder="Account name" value={bank.bankAccountName} onChange={(e) => setBank({ ...bank, bankAccountName: e.target.value })} />
            <input className={fieldClass} placeholder="Account number" value={bank.bankAccountNumber} onChange={(e) => setBank({ ...bank, bankAccountNumber: e.target.value })} />
            <input className={fieldClass} placeholder="Bank name" value={bank.bankName} onChange={(e) => setBank({ ...bank, bankName: e.target.value })} />
            <input className={fieldClass} placeholder="IFSC" value={bank.bankIfsc} onChange={(e) => setBank({ ...bank, bankIfsc: e.target.value.toUpperCase() })} />
            <input className={`${fieldClass} sm:col-span-2`} placeholder="Branch" value={bank.bankBranch} onChange={(e) => setBank({ ...bank, bankBranch: e.target.value })} />
          </div>
          <div className="flex flex-wrap gap-2">
            <button type="button" disabled={otp.isPending} onClick={() => otp.mutate()} className="rounded-lg border border-teal-700 px-3 py-1.5 text-xs font-semibold text-teal-800">
              Send bank OTP
            </button>
            <input className={`${fieldClass} max-w-[8rem]`} placeholder="OTP" value={otpCode} onChange={(e) => setOtpCode(e.target.value)} />
            <button
              type="button"
              disabled={requestReturn.isPending || !otpChallengeId || !otpCode || !reason.trim()}
              onClick={() => requestReturn.mutate()}
              className="rounded-lg bg-orange-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
            >
              Submit request
            </button>
          </div>
          {otpHint && <p className="text-xs text-teal-800">{otpHint}</p>}
        </div>
      )}

      {!planReadOnly && (order.status === "RETURN_REQUESTED" || order.status === "EXCHANGE_REQUESTED") && (
        <div className="space-y-2 rounded-xl border border-slate-200 p-3 text-sm">
          <p className="font-semibold">Self-courier the parcel back</p>
          <input className={fieldClass} placeholder="Courier name" value={returnCourier.courierName} onChange={(e) => setReturnCourier({ ...returnCourier, courierName: e.target.value })} />
          <input className={fieldClass} placeholder="Tracking number" value={returnCourier.trackingNumber} onChange={(e) => setReturnCourier({ ...returnCourier, trackingNumber: e.target.value })} />
          <input className={fieldClass} placeholder="Tracking URL (optional)" value={returnCourier.trackingUrl} onChange={(e) => setReturnCourier({ ...returnCourier, trackingUrl: e.target.value })} />
          <button
            type="button"
            disabled={shipReturn.isPending || !returnCourier.courierName || !returnCourier.trackingNumber}
            onClick={() => shipReturn.mutate()}
            className="rounded-lg bg-slate-800 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
          >
            Submit return tracking
          </button>
        </div>
      )}

      {order.returnShipment?.trackingNumber && (
        <p className="text-xs text-slate-600">
          Return tracking: {order.returnShipment.courierName} · {order.returnShipment.trackingNumber}
        </p>
      )}

      <Timeline order={order} />
      {error && <p className="text-sm text-red-600">{apiErrorMessage(error)}</p>}
    </div>
  );
}

export function SupplierOrderLifecyclePanel({ order }: { order: WholesaleOrder }) {
  const planReadOnly = usePlanReadOnly();
  const qc = useQueryClient();
  const refresh = async () => {
    await qc.invalidateQueries({ queryKey: ["ws-supplier-orders"] });
  };

  const [dispatchForm, setDispatchForm] = useState({ courierName: "", trackingNumber: "", trackingUrl: "" });
  const [checkNote, setCheckNote] = useState("");
  const [refundNote, setRefundNote] = useState("");
  const [exchangeDispatch, setExchangeDispatch] = useState({ courierName: "", trackingNumber: "", trackingUrl: "" });

  const dispatch = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/dispatch`, dispatchForm),
    onSuccess: refresh,
  });
  const received = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/return/received`),
    onSuccess: refresh,
  });
  const check = useMutation({
    mutationFn: (result: "PASSED" | "FAILED") =>
      api.post(`/wholesale/supplier/orders/${order.id}/product-check`, { result, note: checkNote || undefined }),
    onSuccess: refresh,
  });
  const initiateRefund = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/refund/initiate`, { note: refundNote || undefined }),
    onSuccess: refresh,
  });
  const completeRefund = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/refund/complete`, { note: refundNote || undefined }),
    onSuccess: refresh,
  });
  const exchangeReady = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/exchange/ready-to-ship`),
    onSuccess: refresh,
  });
  const exchangeShip = useMutation({
    mutationFn: () => api.post(`/wholesale/supplier/orders/${order.id}/exchange/dispatch`, exchangeDispatch),
    onSuccess: refresh,
  });

  const error =
    dispatch.error ||
    received.error ||
    check.error ||
    initiateRefund.error ||
    completeRefund.error ||
    exchangeReady.error ||
    exchangeShip.error;

  const showDispatch = !planReadOnly && order.status === "READY_FOR_DISPATCH";
  const showReceive =
    !planReadOnly && (order.status === "RETURN_IN_TRANSIT" || order.status === "EXCHANGE_IN_TRANSIT");
  const showCheck = !planReadOnly && (order.status === "PRODUCT_CHECKING" || order.status === "EXCHANGE_CHECKING");
  const showInitiate =
    !planReadOnly &&
    order.status === "PRODUCT_CHECKING" &&
    order.productCheckResult === "PASSED" &&
    order.returnType !== "EXCHANGE";
  const showComplete = !planReadOnly && order.status === "REFUND_INITIATED";
  const showExchangeReady = !planReadOnly && order.status === "EXCHANGE_ACCEPTED";
  const showExchangeShip = !planReadOnly && order.status === "EXCHANGE_READY_TO_SHIP";

  return (
    <div className="space-y-3 border-t border-slate-100 pt-3 text-sm dark:border-slate-800">
      {order.estimatedDispatchAt && <p>Est. dispatch: {formatDateTime(order.estimatedDispatchAt)}</p>}
      {order.paymentSubmittedAt && (
        <p>
          Payment submitted {formatDateTime(order.paymentSubmittedAt)}
          {order.paymentConfirmationNote ? ` — ${order.paymentConfirmationNote}` : ""}
          {order.paymentReceiptUrl ? (
            <>
              {" "}
              ·{" "}
              <a className="text-teal-700 underline" href={order.paymentReceiptUrl} target="_blank" rel="noreferrer">
                Receipt
              </a>
            </>
          ) : null}
        </p>
      )}
      {order.returnShipment?.trackingNumber && (
        <p>
          Buyer return tracking: <strong>{order.returnShipment.courierName}</strong> · {order.returnShipment.trackingNumber}
        </p>
      )}
      {(order.status === "REFUND_INITIATED" || order.status === "PRODUCT_CHECKING" || order.refundBank) && (
        <BankBlock title="Buyer refund bank (pay refund here)" bank={order.refundBank} />
      )}

      {showDispatch && (
        <div className="space-y-2 rounded-xl border border-indigo-200 bg-indigo-50 p-3 dark:border-indigo-900 dark:bg-indigo-950/30">
          <p className="font-semibold">Dispatch with courier</p>
          <input className={fieldClass} placeholder="Courier name" value={dispatchForm.courierName} onChange={(e) => setDispatchForm({ ...dispatchForm, courierName: e.target.value })} />
          <input className={fieldClass} placeholder="Tracking ID" value={dispatchForm.trackingNumber} onChange={(e) => setDispatchForm({ ...dispatchForm, trackingNumber: e.target.value })} />
          <input className={fieldClass} placeholder="Tracking URL (optional)" value={dispatchForm.trackingUrl} onChange={(e) => setDispatchForm({ ...dispatchForm, trackingUrl: e.target.value })} />
          {!order.buyerAddress && (
            <p className="text-xs font-medium text-amber-800">
              Add the buyer delivery address on this order before courier dispatch.
            </p>
          )}
          <button
            type="button"
            disabled={
              dispatch.isPending ||
              !dispatchForm.courierName ||
              !dispatchForm.trackingNumber ||
              !order.buyerAddress
            }
            onClick={() => dispatch.mutate()}
            className="rounded-lg bg-indigo-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
          >
            Mark dispatched
          </button>
        </div>
      )}

      {showReceive && (
        <button type="button" disabled={received.isPending} onClick={() => received.mutate()} className="rounded-lg bg-orange-700 px-3 py-1.5 text-xs font-semibold text-white">
          Mark return parcel received
        </button>
      )}

      {showCheck && (
        <div className="space-y-2 rounded-xl border border-violet-200 p-3">
          <p className="font-semibold">Product check</p>
          <textarea className={fieldClass} rows={2} placeholder="Check notes" value={checkNote} onChange={(e) => setCheckNote(e.target.value)} />
          <div className="flex gap-2">
            <button type="button" disabled={check.isPending} onClick={() => check.mutate("PASSED")} className="rounded-lg bg-emerald-700 px-3 py-1.5 text-xs font-semibold text-white">
              Check passed
            </button>
            <button type="button" disabled={check.isPending} onClick={() => check.mutate("FAILED")} className="rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700">
              Check failed
            </button>
          </div>
        </div>
      )}

      {showInitiate && (
        <div className="space-y-2 rounded-xl border border-fuchsia-200 p-3">
          <p className="font-semibold">Initiate refund</p>
          <BankBlock title="Pay to" bank={order.refundBank} />
          <textarea className={fieldClass} rows={2} placeholder="Refund note" value={refundNote} onChange={(e) => setRefundNote(e.target.value)} />
          <button type="button" disabled={initiateRefund.isPending} onClick={() => initiateRefund.mutate()} className="rounded-lg bg-fuchsia-700 px-3 py-1.5 text-xs font-semibold text-white">
            Mark refund initiated
          </button>
        </div>
      )}

      {showComplete && (
        <div className="space-y-2 rounded-xl border border-emerald-200 p-3">
          <BankBlock title="Refund destination" bank={order.refundBank} />
          <textarea className={fieldClass} rows={2} placeholder="Transfer reference / note" value={refundNote} onChange={(e) => setRefundNote(e.target.value)} />
          <button type="button" disabled={completeRefund.isPending} onClick={() => completeRefund.mutate()} className="rounded-lg bg-emerald-700 px-3 py-1.5 text-xs font-semibold text-white">
            Mark refunded
          </button>
        </div>
      )}

      {showExchangeReady && (
        <button type="button" disabled={exchangeReady.isPending} onClick={() => exchangeReady.mutate()} className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white">
          Accept exchange · ready to ship
        </button>
      )}

      {showExchangeShip && (
        <div className="space-y-2 rounded-xl border border-teal-200 p-3">
          <p className="font-semibold">Ship exchange replacement</p>
          <input className={fieldClass} placeholder="Courier" value={exchangeDispatch.courierName} onChange={(e) => setExchangeDispatch({ ...exchangeDispatch, courierName: e.target.value })} />
          <input className={fieldClass} placeholder="Tracking" value={exchangeDispatch.trackingNumber} onChange={(e) => setExchangeDispatch({ ...exchangeDispatch, trackingNumber: e.target.value })} />
          <button
            type="button"
            disabled={
              exchangeShip.isPending ||
              !exchangeDispatch.courierName ||
              !exchangeDispatch.trackingNumber ||
              !/\b[1-9][0-9]{5}\b/.test(order.buyerAddress || "")
            }
            onClick={() => exchangeShip.mutate()}
            className="rounded-lg bg-teal-800 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
          >
            Mark exchange dispatched
          </button>
        </div>
      )}

      <Timeline order={order} />
      {error && <p className="text-sm text-red-600">{apiErrorMessage(error)}</p>}
      {order.grandTotal != null && order.status === "REFUND_INITIATED" && (
        <p className="text-xs text-slate-500">Refund amount reference: {formatInr(order.grandTotal)}</p>
      )}
    </div>
  );
}
