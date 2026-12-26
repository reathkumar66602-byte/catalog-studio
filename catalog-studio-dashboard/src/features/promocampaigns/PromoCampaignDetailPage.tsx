import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, apiErrorMessage } from "../../api/client";
import { useAuth } from "../../store/auth";
import type { AccountProfile } from "../../types";
import { openCashfreeCheckout } from "../subscription/cashfreeCheckout";
import { promoCampaignApi } from "./api";
import type { PromoUpsert } from "./types";

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

const STATUS_STEPS = [
  { key: "DRAFT", label: "Draft" },
  { key: "PENDING_APPROVAL", label: "Under review" },
  { key: "APPROVED_AWAITING_PAYMENT", label: "Approved — pay" },
  { key: "PAID", label: "Paid" },
  { key: "SENDING", label: "Sending" },
  { key: "COMPLETED", label: "Completed" },
] as const;

function journeyIndex(status: string): number {
  if (["DRAFT", "REJECTED", "CHANGES_REQUESTED"].includes(status)) return 0;
  if (status === "PENDING_APPROVAL") return 1;
  if (["APPROVED_AWAITING_PAYMENT", "PAYMENT_EXPIRED"].includes(status)) return 2;
  if (["PAID", "QUEUED", "SCHEDULED"].includes(status)) return 3;
  if (["SENDING", "RUNNING", "PARTIAL"].includes(status)) return 4;
  if (["COMPLETED", "FAILED", "CANCELLED"].includes(status)) return 5;
  return 0;
}

export function PromoCampaignDetailPage() {
  const { id = "" } = useParams();
  const qc = useQueryClient();
  const { user, updateUser } = useAuth();
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(false);
  const [editName, setEditName] = useState("");
  const [editDescription, setEditDescription] = useState("");
  const [editTitle, setEditTitle] = useState("");
  const [customerPhone, setCustomerPhone] = useState("");
  const [rewardCouponCode, setRewardCouponCode] = useState("");

  const detail = useQuery({
    queryKey: ["promo-campaign", id],
    enabled: Boolean(id),
    queryFn: () => promoCampaignApi.get(id),
  });

  const awaitingPay = ["APPROVED_AWAITING_PAYMENT", "PAYMENT_EXPIRED"].includes(detail.data?.status || "");
  const profile = useQuery({
    queryKey: ["me-profile-mobile"],
    enabled: awaitingPay,
    queryFn: async () => (await api.get("/me")).data.data as AccountProfile,
  });

  const couponConfig = useQuery({
    queryKey: ["referral-config"],
    enabled: awaitingPay,
    queryFn: async () => (await api.get("/referrals/config")).data.data as { checkoutCouponsEnabled: boolean },
    staleTime: 60_000,
    retry: false,
  });
  const showCoupons = couponConfig.data?.checkoutCouponsEnabled !== false;

  const myRewardCoupons = useQuery({
    queryKey: ["my-active-reward-coupons"],
    enabled: awaitingPay && showCoupons,
    queryFn: async () =>
      (await api.get("/referrals/me/coupons")).data.data as {
        code: string;
        discountType: string;
        discountValue: number;
      }[],
    retry: false,
  });

  const couponPreview = useQuery({
    queryKey: ["promo-coupon-preview", id, rewardCouponCode.trim(), detail.data?.payableInr],
    enabled:
      awaitingPay &&
      showCoupons &&
      Boolean(rewardCouponCode.trim()) &&
      Number(detail.data?.payableInr || 0) >= 1,
    queryFn: async () =>
      (
        await api.post("/referrals/me/coupons/quote", {
          code: rewardCouponCode.trim(),
          amount: Number(detail.data?.payableInr || 0),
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

  const profileMobile = (profile.data?.mobile || user?.mobile || "").trim();
  const needsCheckoutPhone = !/^(?:\+?91)?[6-9]\d{9}$/.test(profileMobile.replace(/[\s-]/g, ""));

  const upload = useMutation({
    mutationFn: (file: File) => promoCampaignApi.uploadImage(id, file),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["promo-campaign", id] }),
    onError: (err) => setError(apiErrorMessage(err, "Upload failed")),
  });

  const removeImage = useMutation({
    mutationFn: (imageId: string) => promoCampaignApi.deleteImage(id, imageId),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["promo-campaign", id] }),
  });

  const submit = useMutation({
    mutationFn: () => promoCampaignApi.submit(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["promo-campaign", id] }),
    onError: (err) => setError(apiErrorMessage(err, "Submit failed")),
  });

  const update = useMutation({
    mutationFn: (payload: PromoUpsert) => promoCampaignApi.update(id, payload),
    onSuccess: () => {
      setEditing(false);
      qc.invalidateQueries({ queryKey: ["promo-campaign", id] });
      qc.invalidateQueries({ queryKey: ["promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Update failed")),
  });

  const cancel = useMutation({
    mutationFn: () => promoCampaignApi.cancel(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["promo-campaign", id] }),
    onError: (err) => setError(apiErrorMessage(err, "Cancel failed")),
  });

  const pay = useMutation({
    mutationFn: async () => {
      if (needsCheckoutPhone && customerPhone.replace(/\D/g, "").replace(/^91/, "").length !== 10) {
        throw new Error("Enter a valid 10-digit Indian mobile number to pay");
      }
      const paid = await promoCampaignApi.checkout(id, {
        customerPhone: needsCheckoutPhone ? customerPhone : undefined,
        couponCode: showCoupons && rewardCouponCode.trim() ? rewardCouponCode.trim() : undefined,
      });
      if (needsCheckoutPhone && user) {
        const digits = customerPhone.replace(/\D/g, "").replace(/^91/, "").slice(-10);
        updateUser({ ...user, mobile: digits });
      }
      const session = paid.payment?.paymentSessionId;
      if (!session) throw new Error("Payment session was not created");
      await openCashfreeCheckout(session, "production");
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["promo-campaign", id] });
      qc.invalidateQueries({ queryKey: ["promo-campaigns"] });
    },
    onError: (err) => setError(apiErrorMessage(err, err instanceof Error ? err.message : "Payment failed")),
  });

  const row = detail.data;
  if (detail.isLoading) return <p className="text-sm text-slate-500">Loading…</p>;
  if (!row) return <p className="text-sm text-rose-700">Promotion not found.</p>;

  const imageKinds = new Set([
    "NEWLY_LAUNCH_PRODUCT",
    "SUPPLIER_PRODUCT",
    "CATEGORY_ELECTRONICS",
    "CATEGORY_GENERAL",
    "SEASONAL_OFFER",
    "CUSTOM_PROMO",
    "SPECIAL_OFFER",
    "PRODUCT_PROMOTION",
    "STORE_PROMOTION",
    "GENERAL_ANNOUNCEMENT",
    "FESTIVAL_SEASONAL",
  ]);
  const canEditImages =
    imageKinds.has(row.kind) &&
    ["DRAFT", "REJECTED", "CHANGES_REQUESTED", "PENDING_APPROVAL"].includes(row.status);
  const canEdit = ["DRAFT", "REJECTED", "CHANGES_REQUESTED"].includes(row.status);
  const step = journeyIndex(row.status);

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <Link to="/promo-campaigns" className="text-sm font-medium text-teal-700 hover:underline">
        ← All promotions
      </Link>
      <div className="rounded-2xl border border-slate-200 bg-white p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold">{row.name || row.kind.replaceAll("_", " ")}</h1>
            <p className="text-sm font-semibold text-slate-700">{row.status.replaceAll("_", " ")}</p>
          </div>
          <div className="text-right">
            <div className="text-lg font-semibold">{inr(row.payableInr)}</div>
            <div className="text-xs text-slate-500">
              {row.audienceBand}
              {row.recipientLimit ? ` (${row.recipientLimit.toLocaleString("en-IN")})` : ""} · {row.channels.join(", ")} · ×
              {row.recurrenceCount}
            </div>
          </div>
        </div>

        <ol className="grid gap-2 sm:grid-cols-3 lg:grid-cols-6">
          {STATUS_STEPS.map((s, index) => {
            const active = index === step;
            const done = index < step;
            return (
              <li
                key={s.key}
                className={`rounded-xl border px-2 py-2 text-center text-[11px] font-medium ${
                  active
                    ? "border-teal-600 bg-teal-50 text-teal-900"
                    : done
                      ? "border-emerald-200 bg-emerald-50 text-emerald-800"
                      : "border-slate-200 bg-slate-50 text-slate-500"
                }`}
              >
                {index + 1}. {s.label}
              </li>
            );
          })}
        </ol>

        {row.status === "PENDING_APPROVAL" && (
          <p className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700">
            Catalog Studio is reviewing your offer. You pay only after approval — no charge yet.
          </p>
        )}
        {row.status === "APPROVED_AWAITING_PAYMENT" && (
          <p className="rounded-xl border border-teal-200 bg-teal-50 px-3 py-2 text-sm text-teal-900">
            Approved. Pay the locked quote below to start sending. Provider wallets (Meta / MSG91) are topped up from
            our side using the promotion provider cost estimate.
          </p>
        )}
        {row.channels.includes("SMS") && (
          <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900">
            SMS uses DLT-approved shell text (not your full free-form copy). Email/WhatsApp use your offer wording.
          </p>
        )}
        {row.rejectReason && (
          <p className="rounded-xl bg-amber-50 px-3 py-2 text-sm text-amber-800">Rejected: {row.rejectReason}</p>
        )}
        {row.reviewComment && (
          <p className="rounded-xl bg-blue-50 px-3 py-2 text-sm text-blue-800">
            Changes requested: {row.reviewComment}
          </p>
        )}

        {editing ? (
          <div className="space-y-3 rounded-xl border border-slate-200 p-4">
            <label className="block text-sm font-medium text-slate-700">
              Promotion name
              <input className="mt-1 w-full rounded-xl border px-3 py-2" value={editName} onChange={(e) => setEditName(e.target.value)} />
            </label>
            <label className="block text-sm font-medium text-slate-700">
              Promotional title
              <input className="mt-1 w-full rounded-xl border px-3 py-2" value={editTitle} onChange={(e) => setEditTitle(e.target.value)} />
            </label>
            <label className="block text-sm font-medium text-slate-700">
              Description
              <textarea className="mt-1 min-h-24 w-full rounded-xl border px-3 py-2" value={editDescription} onChange={(e) => setEditDescription(e.target.value)} />
            </label>
            <div className="flex gap-2">
              <button type="button" className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white"
                disabled={!editDescription.trim() || update.isPending}
                onClick={() => update.mutate({
                  kind: row.kind,
                  description: editDescription.trim(),
                  channels: row.channels,
                  audienceBand: row.audienceBand,
                  recurrenceCount: row.recurrenceCount,
                  intervalClass: row.intervalClass,
                  name: editName.trim(),
                  promotionalTitle: editTitle.trim(),
                  objective: row.objective || undefined,
                  shortDescription: row.shortDescription || undefined,
                  landingPageUrl: row.landingPageUrl || undefined,
                  ctaText: row.ctaText || undefined,
                  timezone: row.timezone || undefined,
                  startAt: row.startAt || undefined,
                  endAt: row.endAt || undefined,
                  couponCode: row.couponCode || undefined,
                  discountDetails: row.discountDetails || undefined,
                  recipientLimit: row.recipientLimit || undefined,
                  registrationSort: (row.registrationSort as PromoUpsert["registrationSort"]) || undefined,
                  midJoinDate: row.midJoinDate || undefined,
                  registeredFrom: row.registeredFrom || undefined,
                  registeredTo: row.registeredTo || undefined,
                  interestMatchMode: row.interestMatchMode || undefined,
                  accountTypes: row.accountTypes,
                  states: row.states,
                  cities: row.cities,
                  countries: row.countries,
                  interestIds: row.interestIds,
                  submit: false,
                })}>
                Save changes
              </button>
              <button type="button" className="rounded-xl border px-4 py-2 text-sm" onClick={() => setEditing(false)}>Cancel</button>
            </div>
          </div>
        ) : (
          <>
            <p className="whitespace-pre-wrap text-sm text-slate-700">{row.description}</p>
            {(row.promotionalTitle || row.shortDescription || row.landingPageUrl || row.objective || row.ctaText) && (
              <dl className="grid gap-2 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-2">
                {row.objective && <div><dt className="text-xs text-slate-500">Objective</dt><dd>{row.objective}</dd></div>}
                {row.promotionalTitle && <div><dt className="text-xs text-slate-500">Title</dt><dd>{row.promotionalTitle}</dd></div>}
                {row.shortDescription && <div><dt className="text-xs text-slate-500">Short description</dt><dd>{row.shortDescription}</dd></div>}
                {row.ctaText && <div><dt className="text-xs text-slate-500">Call to action</dt><dd>{row.ctaText}</dd></div>}
                {row.landingPageUrl && <div><dt className="text-xs text-slate-500">Landing page</dt><dd><a className="text-teal-700 hover:underline" href={row.landingPageUrl} target="_blank" rel="noreferrer">{row.landingPageUrl}</a></dd></div>}
                {row.estimatedAudience != null && <div><dt className="text-xs text-slate-500">Estimated audience</dt><dd>{row.estimatedAudience.toLocaleString()}</dd></div>}
                {row.accountTypes?.length ? <div><dt className="text-xs text-slate-500">Accounts</dt><dd>{row.accountTypes.join(", ")}</dd></div> : null}
                {[...(row.cities || []), ...(row.states || []), ...(row.countries || [])].length > 0 && <div><dt className="text-xs text-slate-500">Locations</dt><dd>{[...(row.cities || []), ...(row.states || []), ...(row.countries || [])].join(", ")}</dd></div>}
                {row.startAt && <div><dt className="text-xs text-slate-500">Starts</dt><dd>{new Date(row.startAt).toLocaleString()}</dd></div>}
                {row.endAt && <div><dt className="text-xs text-slate-500">Ends</dt><dd>{new Date(row.endAt).toLocaleString()}</dd></div>}
              </dl>
            )}
          </>
        )}

        {canEditImages && (
          <div className="space-y-2">
            <h2 className="text-sm font-semibold">Photos (optional, up to 10)</h2>
            <input
              type="file"
              accept="image/*"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) upload.mutate(file);
                e.target.value = "";
              }}
            />
            <div className="flex flex-wrap gap-3">
              {row.images.map((img) => (
                <div key={img.id} className="relative">
                  <img src={img.url} alt="" className="h-24 w-24 rounded-xl object-cover" />
                  <button
                    type="button"
                    className="absolute -right-1 -top-1 rounded-full bg-rose-600 px-1.5 text-xs text-white"
                    onClick={() => removeImage.mutate(img.id)}
                  >
                    ×
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

        {row.images.length > 0 && !canEditImages && (
          <div className="flex flex-wrap gap-3">
            {row.images.map((img) => (
              <img key={img.id} src={img.url} alt="" className="h-24 w-24 rounded-xl object-cover" />
            ))}
          </div>
        )}

        <div className="flex flex-wrap gap-2">
          {canEdit && !editing && (
            <button type="button" className="rounded-xl border px-4 py-2 text-sm font-medium"
              onClick={() => {
                setEditName(row.name || "");
                setEditTitle(row.promotionalTitle || "");
                setEditDescription(row.description);
                setEditing(true);
              }}>
              Edit promotion
            </button>
          )}
          {["DRAFT", "REJECTED", "CHANGES_REQUESTED"].includes(row.status) && (
            <button
              type="button"
              className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white"
              onClick={() => submit.mutate()}
            >
              Submit for approval
            </button>
          )}
          {["APPROVED_AWAITING_PAYMENT", "PAYMENT_EXPIRED"].includes(row.status) && (
            <div className="w-full space-y-3 rounded-2xl border border-teal-100 bg-teal-50/50 p-4">
              <p className="text-sm font-semibold text-teal-900">Pay to send this promotion</p>
              <p className="text-xs text-slate-600">
                Same as subscription checkout: Cashfree needs a mobile number for this payment.
              </p>
              {needsCheckoutPhone ? (
                <label className="block text-sm font-medium text-slate-800">
                  Mobile number (required for payment)
                  <input
                    value={customerPhone}
                    onChange={(e) => setCustomerPhone(e.target.value.replace(/[^\d+]/g, "").slice(0, 13))}
                    placeholder="10-digit Indian mobile"
                    className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5"
                    inputMode="tel"
                  />
                </label>
              ) : (
                <p className="text-xs text-slate-600">Paying with profile mobile ending ···{profileMobile.slice(-4)}</p>
              )}
              {showCoupons && (
                <div className="space-y-2">
                  <label className="block text-sm font-medium text-slate-800">
                    Referral reward coupon (optional)
                    <select
                      value={rewardCouponCode}
                      onChange={(e) => {
                        setRewardCouponCode(e.target.value);
                        setError("");
                      }}
                      className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm"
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
                    value={rewardCouponCode}
                    onChange={(e) => {
                      setRewardCouponCode(e.target.value.toUpperCase());
                      setError("");
                    }}
                    placeholder="Or enter a reward coupon code (e.g. RW-XXXXXXXX)"
                    className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 font-mono text-xs uppercase"
                  />
                  {couponPreview.isError && (
                    <p className="text-xs text-rose-700">
                      {apiErrorMessage(couponPreview.error, "Invalid coupon code")}
                    </p>
                  )}
                  {couponPreview.data && (
                    <div className="rounded-xl border border-emerald-200 bg-white px-3 py-2 text-xs text-slate-700">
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
                disabled={pay.isPending || (Boolean(rewardCouponCode.trim()) && couponPreview.isError)}
                className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
                onClick={() => {
                  setError("");
                  pay.mutate();
                }}
              >
                {pay.isPending
                  ? "Opening Cashfree…"
                  : `Pay ${inr(couponPreview.data?.finalAmount ?? row.payableInr)} securely`}
              </button>
            </div>
          )}
          {["DRAFT", "PENDING_APPROVAL", "REJECTED", "CHANGES_REQUESTED", "APPROVED_AWAITING_PAYMENT", "PAYMENT_EXPIRED"].includes(
            row.status,
          ) && (
            <button
              type="button"
              className="rounded-xl border px-4 py-2 text-sm font-medium"
              onClick={() => cancel.mutate()}
            >
              Cancel
            </button>
          )}
        </div>
        {error && <p className="text-sm text-rose-700">{error}</p>}
      </div>

      {row.schedules?.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="mb-3 font-semibold">Send waves</h2>
          <ul className="space-y-2 text-sm">
            {row.schedules.map((s) => (
              <li key={s.id} className="flex justify-between gap-3 border-b border-slate-100 py-2">
                <span>
                  Wave {s.waveIndex + 1} · {new Date(s.runAt).toLocaleString()}
                </span>
                <span>
                  {s.status} · sent {s.sentCount} / failed {s.failedCount}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
