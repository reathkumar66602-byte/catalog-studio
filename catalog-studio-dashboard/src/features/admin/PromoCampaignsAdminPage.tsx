import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiErrorMessage } from "../../api/client";
import { promoCampaignApi } from "../promocampaigns/api";

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function PromoCampaignsAdminPage() {
  const qc = useQueryClient();
  const [status, setStatus] = useState("PENDING_APPROVAL");
  const [rejectId, setRejectId] = useState<string | null>(null);
  const [changesId, setChangesId] = useState<string | null>(null);
  const [reason, setReason] = useState("");
  const [comment, setComment] = useState("");
  const [error, setError] = useState("");

  const list = useQuery({
    queryKey: ["admin-promo-campaigns", status],
    queryFn: () => promoCampaignApi.adminList(status || undefined),
  });

  const approve = useMutation({
    mutationFn: (id: string) => promoCampaignApi.approve(id),
    onSuccess: () => {
      setError("");
      qc.invalidateQueries({ queryKey: ["admin-promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Approve failed")),
  });

  const reject = useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) => promoCampaignApi.reject(id, reason),
    onSuccess: () => {
      setError("");
      setRejectId(null);
      setReason("");
      qc.invalidateQueries({ queryKey: ["admin-promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Reject failed")),
  });

  const requestChanges = useMutation({
    mutationFn: ({ id, comment }: { id: string; comment: string }) =>
      promoCampaignApi.requestChanges(id, comment),
    onSuccess: () => {
      setError("");
      setChangesId(null);
      setComment("");
      qc.invalidateQueries({ queryKey: ["admin-promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Could not request changes")),
  });

  const resend = useMutation({
    mutationFn: (id: string) => promoCampaignApi.resendPayment(id),
    onSuccess: () => {
      setError("");
      qc.invalidateQueries({ queryKey: ["admin-promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Resend failed")),
  });

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Promotions</h1>
        <p className="text-sm text-slate-600">Approve seller outreach requests and send Cashfree payment links.</p>
      </div>

      <select
        className="rounded-xl border px-3 py-2 text-sm"
        value={status}
        onChange={(e) => {
          setError("");
          setStatus(e.target.value);
        }}
      >
        <option value="PENDING_APPROVAL">Pending approval</option>
        <option value="CHANGES_REQUESTED">Changes requested</option>
        <option value="APPROVED_AWAITING_PAYMENT">Awaiting payment</option>
        <option value="PAYMENT_EXPIRED">Payment expired</option>
        <option value="PAID">Paid</option>
        <option value="SCHEDULED">Scheduled</option>
        <option value="RUNNING">Running</option>
        <option value="COMPLETED">Completed</option>
        <option value="REJECTED">Rejected</option>
        <option value="">All (latest 100)</option>
      </select>

      {error && <p className="text-sm text-rose-700">{error}</p>}

      <div className="space-y-3">
        {list.isLoading && <p className="text-sm text-slate-500">Loading…</p>}
        {list.data?.map((row) => (
          <div key={row.id} className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <div className="font-semibold">{row.kind.replaceAll("_", " ")}</div>
                {row.name && <div className="text-sm text-slate-700">{row.name}</div>}
                <div className="text-xs font-medium text-slate-600">{row.status}</div>
                <p className="mt-1 text-sm text-slate-700 whitespace-pre-wrap">{row.description}</p>
                <p className="mt-1 text-xs text-slate-500">
                  {row.channels.join(", ")} · audience {row.audienceBand} · ×{row.recurrenceCount} ·{" "}
                  {row.intervalClass}
                </p>
              </div>
              <div className="text-right text-sm font-semibold">{inr(row.payableInr)}</div>
            </div>
            {row.images?.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {row.images.map((img) => (
                  <img key={img.id} src={img.url} alt="" className="h-16 w-16 rounded-lg object-cover" />
                ))}
              </div>
            )}
            {row.reviewComment && (
              <p className="rounded-xl bg-blue-50 px-3 py-2 text-sm text-blue-800">
                Review comment: {row.reviewComment}
              </p>
            )}
            <div className="flex flex-wrap gap-2">
              {row.status === "PENDING_APPROVAL" && (
                <>
                  <button
                    type="button"
                    className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                    disabled={approve.isPending}
                    onClick={() => {
                      setError("");
                      approve.mutate(row.id);
                    }}
                  >
                    {approve.isPending ? "Approving…" : "Approve"}
                  </button>
                  <button
                    type="button"
                    className="rounded-lg border px-3 py-1.5 text-xs font-medium"
                    onClick={() => {
                      setRejectId(null);
                      setChangesId(row.id);
                    }}
                  >
                    Request changes
                  </button>
                </>
              )}
              {(row.status === "APPROVED_AWAITING_PAYMENT" || row.status === "PAYMENT_EXPIRED") && (
                <button
                  type="button"
                  className="rounded-lg border px-3 py-1.5 text-xs font-medium"
                  onClick={() => resend.mutate(row.id)}
                >
                  Resend payment
                </button>
              )}
              {[
                "PENDING_APPROVAL",
                "CHANGES_REQUESTED",
                "APPROVED_AWAITING_PAYMENT",
                "PAYMENT_EXPIRED",
                "PAID",
                "SCHEDULED",
                "RUNNING",
                "PAUSED",
              ].includes(row.status) && (
                <button
                  type="button"
                  className="rounded-lg border border-rose-200 px-3 py-1.5 text-xs font-medium text-rose-700"
                  onClick={() => {
                    setChangesId(null);
                    setRejectId(row.id);
                  }}
                >
                  Reject{["PAID", "SCHEDULED", "RUNNING", "PAUSED"].includes(row.status) ? " + refund" : ""}
                </button>
              )}
            </div>
            {row.payment?.refundId && (
              <p className="rounded-xl bg-emerald-50 px-3 py-2 text-sm text-emerald-800">
                Refund {row.payment.status}: ₹{Number(row.payment.refundAmountInr || row.payment.amountInr).toLocaleString("en-IN")}
                {" · "}
                {row.payment.refundId}
                {row.payment.refundStatus ? ` · ${row.payment.refundStatus}` : ""}
              </p>
            )}
            {rejectId === row.id && (
              <div className="space-y-2">
                {["PAID", "SCHEDULED", "RUNNING", "PAUSED"].includes(row.status) && (
                  <p className="text-xs text-amber-800">
                    Paid amount will be refunded automatically to the payer&apos;s original Cashfree payment method.
                  </p>
                )}
                <div className="flex flex-wrap gap-2">
                  <input
                    className="min-w-[220px] flex-1 rounded-lg border px-3 py-1.5 text-sm"
                    placeholder="Reject reason"
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                  />
                  <button
                    type="button"
                    className="rounded-lg bg-rose-700 px-3 py-1.5 text-xs font-semibold text-white"
                    disabled={!reason.trim()}
                    onClick={() => reject.mutate({ id: row.id, reason: reason.trim() })}
                  >
                    Confirm reject
                  </button>
                </div>
              </div>
            )}
            {changesId === row.id && (
              <div className="flex flex-wrap gap-2">
                <input
                  className="min-w-[220px] flex-1 rounded-lg border px-3 py-1.5 text-sm"
                  placeholder="Explain what the seller should change"
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                />
                <button
                  type="button"
                  className="rounded-lg bg-blue-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                  disabled={!comment.trim() || requestChanges.isPending}
                  onClick={() => requestChanges.mutate({ id: row.id, comment: comment.trim() })}
                >
                  Send request
                </button>
              </div>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}
