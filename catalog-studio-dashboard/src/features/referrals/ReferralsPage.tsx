import { useQuery } from "@tanstack/react-query";
import { Check, Copy, Gift, Share2, TicketPercent, Users } from "lucide-react";
import { useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { MyReferralSummary, RewardCoupon } from "./types";

function formatDiscount(type: "PERCENT" | "FIXED", value: number) {
  return type === "PERCENT" ? `${Number(value)}% OFF` : `₹${Number(value)} OFF`;
}

function formatDate(iso?: string | null) {
  if (!iso) return "—";
  return new Date(iso).toLocaleDateString("en-IN", { day: "2-digit", month: "short", year: "numeric" });
}

export function ReferralsPage() {
  const [copiedKey, setCopiedKey] = useState<string>("");

  const { data, isLoading, error } = useQuery({
    queryKey: ["my-referrals"],
    queryFn: async () => (await api.get("/referrals/me")).data.data as MyReferralSummary,
  });

  async function copy(text: string, key: string) {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(""), 2000);
    } catch {
      // ignore clipboard errors
    }
  }

  if (isLoading) return <p className="text-sm text-slate-500">Loading your referral details…</p>;
  if (error || !data) {
    return <p className="text-sm text-red-600">{apiErrorMessage(error, "Could not load referral details")}</p>;
  }

  if (!data.referralProgramEnabled) {
    return (
      <div className="mx-auto max-w-2xl rounded-2xl border border-slate-200 bg-white p-8 text-center dark:border-slate-800 dark:bg-slate-900">
        <Gift className="mx-auto text-slate-400" size={32} />
        <h1 className="mt-3 text-xl font-semibold">Referral program is currently paused</h1>
        <p className="mt-1 text-sm text-slate-500">
          Please check back later. Any active reward coupons you already earned will appear when checkout coupons are enabled.
        </p>
      </div>
    );
  }

  const shareUrl = `${window.location.origin}${data.sharePath}`;
  const rewardText = formatDiscount(data.rewardType, data.rewardValue);
  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(
    `Join Catalog Studio using my referral code ${data.referralCode} or signup link: ${shareUrl}`,
  )}`;

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Refer &amp; Earn</h1>
        <p className="mt-1 text-sm text-slate-500">
          Share your personal referral code. When a new seller signs up and verifies their account using your code, you receive a{" "}
          <span className="font-semibold text-teal-700 dark:text-teal-400">1-time {rewardText}</span> coupon usable on any payment
          (Subscriptions, Promotions, Extra Store Seats, or Wholesale Store orders).
        </p>
      </div>

      {/* Share Card */}
      <section className="rounded-2xl border border-teal-200 bg-gradient-to-br from-teal-50 via-white to-sky-50 p-6 dark:border-teal-900 dark:from-slate-900 dark:via-slate-900 dark:to-slate-800">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-teal-700 dark:text-teal-400">
              Your personal referral code
            </p>
            <p className="mt-1 font-mono text-3xl font-bold tracking-wider text-slate-900 dark:text-white">
              {data.referralCode}
            </p>
            <p className="mt-1 text-xs text-slate-600 dark:text-slate-400">
              Reward per verified signup: <strong>{rewardText}</strong>
              {data.maxDiscount ? ` (up to ₹${Number(data.maxDiscount)})` : ""}
              {data.expiryDays ? ` · valid ${data.expiryDays} days` : ""} · single-use
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => copy(data.referralCode, "code")}
              className="inline-flex items-center gap-2 rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800"
            >
              {copiedKey === "code" ? <Check size={16} /> : <Copy size={16} />}
              {copiedKey === "code" ? "Code copied" : "Copy code"}
            </button>
            <button
              type="button"
              onClick={() => copy(shareUrl, "link")}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            >
              {copiedKey === "link" ? <Check size={16} /> : <Share2 size={16} />}
              {copiedKey === "link" ? "Link copied" : "Copy signup link"}
            </button>
            <a
              href={whatsappUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-2 rounded-xl border border-emerald-300 bg-emerald-50 px-4 py-2.5 text-sm font-medium text-emerald-800 hover:bg-emerald-100"
            >
              Share on WhatsApp
            </a>
          </div>
        </div>
      </section>

      {/* Stats */}
      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard icon={Users} label="Total referrals" value={String(data.totalReferrals)} />
        <StatCard icon={Gift} label="Verified & rewarded" value={String(data.rewardedReferrals)} />
        <StatCard icon={TicketPercent} label="Active 1-time coupons" value={String(data.activeCouponsCount)} />
      </div>

      {/* Earned Reward Coupons */}
      <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold">My 1-time reward coupons</h2>
          <span className="text-xs text-slate-500">Apply during checkout · valid once only</span>
        </div>
        {data.rewardCoupons.length === 0 ? (
          <p className="rounded-xl bg-slate-50 p-4 text-sm text-slate-500 dark:bg-slate-800/50">
            No reward coupons yet. Share your code above to earn your first {rewardText} coupon!
          </p>
        ) : (
          <div className="grid gap-3 md:grid-cols-2">
            {data.rewardCoupons.map((coupon) => (
              <CouponTile
                key={coupon.id}
                coupon={coupon}
                copied={copiedKey === coupon.code}
                onCopy={() => copy(coupon.code, coupon.code)}
              />
            ))}
          </div>
        )}
      </section>

      {/* Referral History */}
      <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-lg font-semibold">Referral history</h2>
        {data.referrals.length === 0 ? (
          <p className="text-sm text-slate-500">Nobody has signed up with your code yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 text-xs uppercase text-slate-500 dark:border-slate-800">
                <tr>
                  <th className="py-2 pr-4">Referred user</th>
                  <th className="py-2 pr-4">Signed up</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2">Rewarded on</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {data.referrals.map((row) => (
                  <tr key={row.id}>
                    <td className="py-2.5 pr-4 font-medium">{row.referredEmailMasked}</td>
                    <td className="py-2.5 pr-4 text-slate-500">{formatDate(row.createdAt)}</td>
                    <td className="py-2.5 pr-4">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium ${
                          row.status === "REWARDED"
                            ? "bg-emerald-100 text-emerald-800"
                            : "bg-amber-100 text-amber-800"
                        }`}
                      >
                        {row.status === "REWARDED" ? "Coupon unlocked" : "Pending verification"}
                      </span>
                    </td>
                    <td className="py-2.5 text-slate-500">{formatDate(row.rewardedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

function StatCard({ icon: Icon, label, value }: { icon: typeof Users; label: string; value: string }) {
  return (
    <div className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-teal-50 text-teal-700 dark:bg-teal-950 dark:text-teal-300">
        <Icon size={20} />
      </div>
      <div>
        <p className="text-xs text-slate-500">{label}</p>
        <p className="text-xl font-bold">{value}</p>
      </div>
    </div>
  );
}

function CouponTile({
  coupon,
  copied,
  onCopy,
}: {
  coupon: RewardCoupon;
  copied: boolean;
  onCopy: () => void;
}) {
  const usable = coupon.status === "ACTIVE";
  const badge =
    coupon.status === "ACTIVE"
      ? "bg-emerald-100 text-emerald-800"
      : coupon.status === "USED"
        ? "bg-slate-200 text-slate-700"
        : coupon.status === "RESERVED"
          ? "bg-amber-100 text-amber-800"
          : "bg-rose-100 text-rose-800";

  return (
    <div className="flex items-center justify-between gap-3 rounded-xl border border-slate-200 p-4 dark:border-slate-800">
      <div>
        <div className="flex items-center gap-2">
          <span className="font-mono text-base font-bold">{coupon.code}</span>
          <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${badge}`}>{coupon.status}</span>
        </div>
        <p className="mt-1 text-sm font-medium text-teal-700 dark:text-teal-400">
          {formatDiscount(coupon.discountType, coupon.discountValue)}
          {coupon.maxDiscount ? ` (max ₹${Number(coupon.maxDiscount)})` : ""}
        </p>
        <p className="mt-0.5 text-xs text-slate-500">
          {coupon.status === "USED"
            ? `Used on ${coupon.usedPaymentType || "payment"} · ${formatDate(coupon.usedAt)}`
            : coupon.expiresAt
              ? `Expires ${formatDate(coupon.expiresAt)}`
              : "No expiry · single-use"}
        </p>
      </div>
      {usable && (
        <button
          type="button"
          onClick={onCopy}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
        >
          {copied ? <Check size={14} /> : <Copy size={14} />}
          {copied ? "Copied" : "Copy"}
        </button>
      )}
    </div>
  );
}
