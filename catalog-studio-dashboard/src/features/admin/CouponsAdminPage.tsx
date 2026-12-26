import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckCircle2, Settings2, Store, Trash2, XCircle } from "lucide-react";
import { type FormEvent, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { AdminStoreCoupon, CouponProgramConfig } from "../referrals/types";

export function CouponsAdminPage() {
  const qc = useQueryClient();
  const [statusFilter, setStatusFilter] = useState<string>("PENDING_APPROVAL");
  const [rejectingId, setRejectingId] = useState<string | null>(null);
  const [rejectReason, setRejectReason] = useState("");

  const settingsQuery = useQuery({
    queryKey: ["admin-coupon-settings"],
    queryFn: async () => (await api.get("/admin/coupons/settings")).data.data as CouponProgramConfig,
  });

  const storeCouponsQuery = useQuery({
    queryKey: ["admin-store-coupons", statusFilter],
    queryFn: async () => {
      const qs = statusFilter ? `?status=${encodeURIComponent(statusFilter)}` : "";
      return (await api.get(`/wholesale/admin/coupons${qs}`)).data.data as AdminStoreCoupon[];
    },
  });

  const saveSettings = useMutation({
    mutationFn: (payload: Record<string, unknown>) => api.put("/admin/coupons/settings", payload),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["admin-coupon-settings"] });
      await qc.invalidateQueries({ queryKey: ["referral-config"] });
    },
  });

  const approve = useMutation({
    mutationFn: (id: string) => api.post(`/wholesale/admin/coupons/${id}/approve`),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["admin-store-coupons"] });
      await qc.invalidateQueries({ queryKey: ["public-store-discounts"] });
    },
  });

  const reject = useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) =>
      api.post(`/wholesale/admin/coupons/${id}/reject`, { reason }),
    onSuccess: async () => {
      setRejectingId(null);
      setRejectReason("");
      await qc.invalidateQueries({ queryKey: ["admin-store-coupons"] });
      await qc.invalidateQueries({ queryKey: ["public-store-discounts"] });
    },
  });

  const removeCoupon = useMutation({
    mutationFn: (id: string) => api.delete(`/wholesale/admin/coupons/${id}`),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["admin-store-coupons"] });
      await qc.invalidateQueries({ queryKey: ["public-store-discounts"] });
    },
  });

  function onSaveSettings(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const f = new FormData(event.currentTarget);
    const maxDisc = String(f.get("referralMaxDiscount") || "").trim();
    const expiry = String(f.get("referralExpiryDays") || "").trim();
    saveSettings.mutate({
      referralProgramEnabled: f.get("referralProgramEnabled") === "on",
      signupCouponEnabled: f.get("signupCouponEnabled") === "on",
      checkoutCouponsEnabled: f.get("checkoutCouponsEnabled") === "on",
      landingDiscountsEnabled: f.get("landingDiscountsEnabled") === "on",
      referralRewardType: String(f.get("referralRewardType") || "PERCENT"),
      referralRewardValue: Number(f.get("referralRewardValue") || 50),
      referralMaxDiscount: maxDisc ? Number(maxDisc) : null,
      referralExpiryDays: expiry ? Number(expiry) : null,
    });
  }

  const s = settingsQuery.data;

  return (
    <div className="mx-auto max-w-5xl space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">Coupons &amp; Referrals Control</h1>
        <p className="mt-1 text-sm text-slate-500">
          Switch coupon features ON/OFF anytime, tune referral reward percentages (e.g., 50% → 25%), and approve or reject
          supplier store discount coupons.
        </p>
      </div>

      {/* Master Settings & ON/OFF Switches */}
      {settingsQuery.isLoading ? (
        <p className="text-sm text-slate-500">Loading settings…</p>
      ) : settingsQuery.isError || !s ? (
        <p className="text-sm text-red-600">{apiErrorMessage(settingsQuery.error, "Could not load settings")}</p>
      ) : (
        <form
          onSubmit={onSaveSettings}
          className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900"
        >
          <div className="flex items-center gap-2">
            <Settings2 size={18} className="text-teal-700" />
            <h2 className="text-lg font-semibold">Feature Switches &amp; Referral Discount Rules</h2>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <ToggleCheckbox
              name="referralProgramEnabled"
              defaultChecked={s.referralProgramEnabled}
              title="Referral Program (User Menu)"
              hint="Show 'Refer & Earn' in logged-in users' menu and unlock referral rewards."
            />
            <ToggleCheckbox
              name="signupCouponEnabled"
              defaultChecked={s.signupCouponEnabled}
              title="Signup Referral / Coupon Field"
              hint="Show the referral/coupon code input box on the Signup page."
            />
            <ToggleCheckbox
              name="checkoutCouponsEnabled"
              defaultChecked={s.checkoutCouponsEnabled}
              title="Checkout Coupon Redemption"
              hint="Allow applying coupons during Subscriptions, Promotions, Store Seats, and Wholesale orders."
            />
            <ToggleCheckbox
              name="landingDiscountsEnabled"
              defaultChecked={s.landingDiscountsEnabled}
              title="Landing Page Running Discounts"
              hint="Show currently running approved store discounts & referral offer on the home page."
            />
          </div>

          <div className="grid gap-4 border-t border-slate-200 pt-4 dark:border-slate-800 sm:grid-cols-4">
            <label className="space-y-1 text-sm">
              <span className="font-medium">Reward type</span>
              <select
                name="referralRewardType"
                defaultValue={s.referralRewardType}
                className="w-full rounded-xl border border-slate-200 px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="PERCENT">Percent (%)</option>
                <option value="FIXED">Fixed (₹)</option>
              </select>
            </label>
            <label className="space-y-1 text-sm">
              <span className="font-medium">Reward value</span>
              <input
                name="referralRewardValue"
                type="number"
                min={0.01}
                step="0.01"
                required
                defaultValue={s.referralRewardValue}
                className="w-full rounded-xl border border-slate-200 px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
              />
            </label>
            <label className="space-y-1 text-sm">
              <span className="font-medium">Max discount (₹, opt)</span>
              <input
                name="referralMaxDiscount"
                type="number"
                min={0}
                step="0.01"
                defaultValue={s.referralMaxDiscount ?? ""}
                placeholder="e.g. 2000"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
              />
              <span className="block text-[11px] text-slate-500">
                Default ₹2,000 cap protects yearly plans, WhatsApp promos, and large wholesale orders.
              </span>
            </label>
            <label className="space-y-1 text-sm">
              <span className="font-medium">Expiry days (opt)</span>
              <input
                name="referralExpiryDays"
                type="number"
                min={1}
                defaultValue={s.referralExpiryDays ?? ""}
                placeholder="Never"
                className="w-full rounded-xl border border-slate-200 px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
              />
            </label>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="submit"
              disabled={saveSettings.isPending}
              className="rounded-xl bg-teal-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
            >
              {saveSettings.isPending ? "Saving…" : "Save settings"}
            </button>
            {saveSettings.isSuccess && <span className="text-sm text-emerald-700">Saved! Changes are live immediately.</span>}
            {saveSettings.isError && (
              <span className="text-sm text-red-600">{apiErrorMessage(saveSettings.error, "Could not save")}</span>
            )}
          </div>
        </form>
      )}

      {/* Supplier Store Coupon Approvals */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Store size={18} className="text-teal-700" />
            <h2 className="text-lg font-semibold">Supplier Store Coupon Approvals</h2>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {[
              { id: "PENDING_APPROVAL", label: "Pending" },
              { id: "APPROVED", label: "Approved" },
              { id: "REJECTED", label: "Rejected" },
              { id: "", label: "All" },
            ].map((tab) => (
              <button
                key={tab.id || "all"}
                type="button"
                onClick={() => setStatusFilter(tab.id)}
                className={`rounded-lg px-3 py-1.5 text-xs font-semibold ${
                  statusFilter === tab.id
                    ? "bg-teal-700 text-white"
                    : "border border-slate-200 text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        {storeCouponsQuery.isLoading && <p className="text-sm text-slate-500">Loading store coupons…</p>}
        {storeCouponsQuery.isError && (
          <p className="text-sm text-red-600">{apiErrorMessage(storeCouponsQuery.error, "Could not load store coupons")}</p>
        )}

        {!storeCouponsQuery.isLoading && (storeCouponsQuery.data || []).length === 0 && (
          <p className="rounded-xl bg-slate-50 p-4 text-sm text-slate-500 dark:bg-slate-800/50">
            No supplier coupons in this status.
          </p>
        )}

        <div className="space-y-3">
          {(storeCouponsQuery.data || []).map((c) => (
            <div
              key={c.id}
              className="rounded-xl border border-slate-200 p-4 dark:border-slate-800"
            >
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-base font-bold">{c.code}</span>
                    <span className="rounded-full bg-teal-50 px-2.5 py-0.5 text-xs font-semibold text-teal-800">
                      {c.discountType === "PERCENT" ? `${Number(c.discountValue)}% OFF` : `₹${Number(c.discountValue)} OFF`}
                    </span>
                    <ApprovalBadge status={c.approvalStatus} />
                  </div>
                  <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
                    Store: <strong>{c.storeName}</strong>
                    {c.minOrder ? ` · Min order ₹${Number(c.minOrder)}` : ""}
                    {c.maxDiscount ? ` · Max ₹${Number(c.maxDiscount)}` : ""}
                    {` · Used ${c.usedCount}${c.usageLimit ? `/${c.usageLimit}` : ""}`}
                    {c.oneTimePerBuyer ? " · 1x per buyer" : ""}
                  </p>
                  {c.rejectionReason && (
                    <p className="mt-1 text-xs text-rose-600">Rejection reason: {c.rejectionReason}</p>
                  )}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {c.approvalStatus !== "APPROVED" && (
                    <button
                      type="button"
                      disabled={approve.isPending}
                      onClick={() => approve.mutate(c.id)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                    >
                      <CheckCircle2 size={14} /> Approve
                    </button>
                  )}
                  {c.approvalStatus !== "REJECTED" && (
                    <button
                      type="button"
                      onClick={() => {
                        setRejectingId(rejectingId === c.id ? null : c.id);
                        setRejectReason("");
                      }}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-amber-300 px-3 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-50"
                    >
                      <XCircle size={14} /> Reject
                    </button>
                  )}
                  <button
                    type="button"
                    disabled={removeCoupon.isPending}
                    onClick={() => removeCoupon.mutate(c.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-50"
                  >
                    <Trash2 size={14} /> Delete
                  </button>
                </div>
              </div>

              {rejectingId === c.id && (
                <div className="mt-3 flex flex-wrap gap-2 border-t border-slate-100 pt-3 dark:border-slate-800">
                  <input
                    value={rejectReason}
                    onChange={(e) => setRejectReason(e.target.value)}
                    placeholder="Reason for rejection (optional)"
                    className="min-w-[240px] flex-1 rounded-lg border border-slate-200 px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                  <button
                    type="button"
                    disabled={reject.isPending}
                    onClick={() => reject.mutate({ id: c.id, reason: rejectReason })}
                    className="rounded-lg bg-rose-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-800"
                  >
                    Confirm reject
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}

function ToggleCheckbox({
  name,
  defaultChecked,
  title,
  hint,
}: {
  name: string;
  defaultChecked: boolean;
  title: string;
  hint: string;
}) {
  return (
    <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-slate-200 p-3.5 hover:bg-slate-50 dark:border-slate-800 dark:hover:bg-slate-800/40">
      <input type="checkbox" name={name} defaultChecked={defaultChecked} className="mt-1 h-4 w-4 accent-teal-700" />
      <div>
        <p className="text-sm font-semibold">{title}</p>
        <p className="text-xs text-slate-500">{hint}</p>
      </div>
    </label>
  );
}

function ApprovalBadge({ status }: { status: AdminStoreCoupon["approvalStatus"] }) {
  const style =
    status === "APPROVED"
      ? "bg-emerald-100 text-emerald-800"
      : status === "REJECTED"
        ? "bg-rose-100 text-rose-800"
        : "bg-amber-100 text-amber-800";
  const label =
    status === "APPROVED" ? "Approved" : status === "REJECTED" ? "Rejected" : "Pending approval";
  return <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${style}`}>{label}</span>;
}
