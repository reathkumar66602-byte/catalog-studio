import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiErrorMessage } from "../../api/client";
import { openCashfreeCheckout } from "../subscription/cashfreeCheckout";
import { promoCampaignApi } from "./api";
import type { PromoUpsert } from "./types";

function inr(v?: number | null) {
  return `₹${Number(v || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function PromoCampaignDetailPage() {
  const { id = "" } = useParams();
  const qc = useQueryClient();
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(false);
  const [editName, setEditName] = useState("");
  const [editDescription, setEditDescription] = useState("");
  const [editTitle, setEditTitle] = useState("");

  const detail = useQuery({
    queryKey: ["promo-campaign", id],
    enabled: Boolean(id),
    queryFn: () => promoCampaignApi.get(id),
  });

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
      const session = detail.data?.payment?.paymentSessionId;
      if (!session) throw new Error("No payment session");
      await openCashfreeCheckout(session, "production");
    },
    onError: (err) => setError(err instanceof Error ? err.message : "Payment failed"),
  });

  const row = detail.data;
  if (detail.isLoading) return <p className="text-sm text-slate-500">Loading…</p>;
  if (!row) return <p className="text-sm text-rose-700">Campaign not found.</p>;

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

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <Link to="/promo-campaigns" className="text-sm font-medium text-teal-700 hover:underline">
        ← All promoted campaigns
      </Link>
      <div className="rounded-2xl border border-slate-200 bg-white p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold">{row.name || row.kind.replaceAll("_", " ")}</h1>
            <p className="text-sm font-semibold text-slate-700">{row.status}</p>
          </div>
          <div className="text-right">
            <div className="text-lg font-semibold">{inr(row.payableInr)}</div>
            <div className="text-xs text-slate-500">
              {row.audienceBand} · {row.channels.join(", ")} · ×{row.recurrenceCount}
            </div>
          </div>
        </div>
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
              Campaign name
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
              Edit campaign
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
          {row.status === "APPROVED_AWAITING_PAYMENT" && row.payment?.paymentSessionId && (
            <button
              type="button"
              className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white"
              onClick={() => pay.mutate()}
            >
              Pay {inr(row.payableInr)}
            </button>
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
