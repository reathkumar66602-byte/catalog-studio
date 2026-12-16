import { FormEvent, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  AlertTriangle,
  CheckCircle2,
  ExternalLink,
  Plug,
  RefreshCw,
  ShieldAlert,
  Wallet,
} from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";

type MenuFeature = { label: string; path: string };

type Integration = {
  serviceKey: string;
  displayName: string;
  vendor: string;
  category: string;
  description: string;
  menuFeatures: MenuFeature[];
  microservices: string[];
  portalUrl: string;
  docsUrl: string;
  runtimeConfigured: boolean;
  runtimeDetail: string;
  walletBalance: number | null;
  walletCurrency: string;
  warningThreshold: number | null;
  criticalThreshold: number | null;
  balanceAlert: "OK" | "WARNING" | "CRITICAL" | "UNKNOWN";
  subscriptionEndsOn: string | null;
  daysUntilSubscriptionEnd: number | null;
  subscriptionAlert: "OK" | "EXPIRING_SOON" | "EXPIRED" | "UNKNOWN";
  notes: string;
  lastReviewedAt: string | null;
  updatedAt: string;
};

type Dashboard = {
  generatedAt: string;
  totalServices: number;
  configuredCount: number;
  balanceWarningCount: number;
  balanceCriticalCount: number;
  subscriptionExpiringCount: number;
  subscriptionExpiredCount: number;
  services: Integration[];
};

type EditForm = {
  walletBalance: string;
  warningThreshold: string;
  criticalThreshold: string;
  subscriptionEndsOn: string;
  notes: string;
  portalUrl: string;
};

function money(value: number | null | undefined, currency: string) {
  if (value == null || Number.isNaN(Number(value))) return "—";
  try {
    return Number(value).toLocaleString("en-IN", {
      style: "currency",
      currency: currency || "INR",
      maximumFractionDigits: 2,
    });
  } catch {
    return `${currency} ${Number(value).toFixed(2)}`;
  }
}

function balanceTone(alert: Integration["balanceAlert"]) {
  if (alert === "CRITICAL") return "border-rose-200 bg-rose-50 text-rose-800";
  if (alert === "WARNING") return "border-amber-200 bg-amber-50 text-amber-900";
  if (alert === "OK") return "border-emerald-200 bg-emerald-50 text-emerald-800";
  return "border-slate-200 bg-slate-50 text-slate-600";
}

function subTone(alert: Integration["subscriptionAlert"]) {
  if (alert === "EXPIRED") return "border-rose-200 bg-rose-50 text-rose-800";
  if (alert === "EXPIRING_SOON") return "border-amber-200 bg-amber-50 text-amber-900";
  if (alert === "OK") return "border-emerald-200 bg-emerald-50 text-emerald-800";
  return "border-slate-200 bg-slate-50 text-slate-600";
}

function toForm(row: Integration): EditForm {
  return {
    walletBalance: row.walletBalance == null ? "" : String(row.walletBalance),
    warningThreshold: row.warningThreshold == null ? "" : String(row.warningThreshold),
    criticalThreshold: row.criticalThreshold == null ? "" : String(row.criticalThreshold),
    subscriptionEndsOn: row.subscriptionEndsOn ?? "",
    notes: row.notes ?? "",
    portalUrl: row.portalUrl ?? "",
  };
}

function parseOptionalNumber(raw: string): number | null {
  const t = raw.trim();
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
}

export function IntegrationsAdminPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const [editingKey, setEditingKey] = useState<string | null>(null);
  const [form, setForm] = useState<EditForm | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const { data, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ["admin-integrations"],
    queryFn: async () => (await api.get("/admin/integrations")).data.data as Dashboard,
    refetchInterval: 60_000,
  });

  const saveMutation = useMutation({
    mutationFn: async ({ key, payload }: { key: string; payload: Record<string, unknown> }) =>
      (await api.put(`/admin/integrations/${key}`, payload)).data.data as Integration,
    onSuccess: () => {
      setNotice("Integration updated.");
      setEditingKey(null);
      setForm(null);
      qc.invalidateQueries({ queryKey: ["admin-integrations"] });
    },
  });

  const alertRows = useMemo(() => {
    if (!data) return [];
    return data.services.filter(
      (s) =>
        s.balanceAlert === "WARNING" ||
        s.balanceAlert === "CRITICAL" ||
        s.subscriptionAlert === "EXPIRING_SOON" ||
        s.subscriptionAlert === "EXPIRED",
    );
  }, [data]);

  function openEdit(row: Integration) {
    setEditingKey(row.serviceKey);
    setForm(toForm(row));
    setNotice(null);
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!editingKey || !form) return;
    saveMutation.mutate({
      key: editingKey,
      payload: {
        walletBalance: parseOptionalNumber(form.walletBalance),
        warningThreshold: parseOptionalNumber(form.warningThreshold),
        criticalThreshold: parseOptionalNumber(form.criticalThreshold),
        subscriptionEndsOn: form.subscriptionEndsOn.trim() || null,
        notes: form.notes,
        portalUrl: form.portalUrl.trim() || null,
      },
    });
  }

  if (isLoading) return <p>{t("admin.integrations.loading")}</p>;
  if (error || !data) {
    return <p className="text-red-600">{apiErrorMessage(error, t("admin.integrations.loadFail"))}</p>;
  }

  const editing = data.services.find((s) => s.serviceKey === editingKey) ?? null;

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-slate-900">{t("admin.integrations.title")}</h1>
          <p className="mt-1 max-w-3xl text-slate-500">{t("admin.integrations.subtitle")}</p>
          <p className="mt-1 text-xs text-slate-400">
            {data.totalServices} vendors · Updated {new Date(data.generatedAt).toLocaleString("en-IN")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => refetch()}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
        <Stat label="Configured" value={`${data.configuredCount}/${data.totalServices}`} hint="Credentials live in env" />
        <Stat
          label="Balance critical"
          value={String(data.balanceCriticalCount)}
          hint="≤ critical threshold"
          tone={data.balanceCriticalCount > 0 ? "danger" : "ok"}
        />
        <Stat
          label="Balance warning"
          value={String(data.balanceWarningCount)}
          hint="≤ warning threshold"
          tone={data.balanceWarningCount > 0 ? "warn" : "ok"}
        />
        <Stat
          label="Sub ending ≤30d"
          value={String(data.subscriptionExpiringCount)}
          hint="Renew soon"
          tone={data.subscriptionExpiringCount > 0 ? "warn" : "ok"}
        />
        <Stat
          label="Sub expired"
          value={String(data.subscriptionExpiredCount)}
          hint="Action required"
          tone={data.subscriptionExpiredCount > 0 ? "danger" : "ok"}
        />
      </div>

      {alertRows.length > 0 && (
        <section className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4">
          <div className="flex items-center gap-2 text-sm font-semibold text-amber-950">
            <ShieldAlert className="h-4 w-4" />
            Attention queue ({alertRows.length})
          </div>
          <ul className="mt-3 space-y-2 text-sm text-amber-950">
            {alertRows.map((row) => (
              <li key={row.serviceKey} className="flex flex-wrap items-center gap-2">
                <span className="font-medium">{row.displayName}</span>
                {row.balanceAlert === "CRITICAL" || row.balanceAlert === "WARNING" ? (
                  <span className={`rounded-full border px-2 py-0.5 text-xs ${balanceTone(row.balanceAlert)}`}>
                    Balance {row.balanceAlert}
                  </span>
                ) : null}
                {row.subscriptionAlert === "EXPIRED" || row.subscriptionAlert === "EXPIRING_SOON" ? (
                  <span className={`rounded-full border px-2 py-0.5 text-xs ${subTone(row.subscriptionAlert)}`}>
                    Sub {row.subscriptionAlert.replaceAll("_", " ")}
                  </span>
                ) : null}
                {row.portalUrl ? (
                  <a
                    href={row.portalUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1 text-teal-800 underline-offset-2 hover:underline"
                  >
                    Open portal <ExternalLink className="h-3 w-3" />
                  </a>
                ) : null}
              </li>
            ))}
          </ul>
        </section>
      )}

      {notice ? <p className="text-sm text-emerald-700">{notice}</p> : null}
      {saveMutation.isError ? (
        <p className="text-sm text-rose-600">{apiErrorMessage(saveMutation.error, "Save failed")}</p>
      ) : null}

      <div className="grid gap-4 xl:grid-cols-2">
        {data.services.map((row) => (
          <article key={row.serviceKey} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex items-start justify-between gap-3">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-lg font-semibold text-slate-900">{row.displayName}</h2>
                  <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600">{row.category}</span>
                </div>
                <p className="mt-0.5 text-xs text-slate-400">{row.vendor}</p>
                <p className="mt-2 text-sm text-slate-600">{row.description}</p>
              </div>
              <Plug className={`h-5 w-5 shrink-0 ${row.runtimeConfigured ? "text-teal-700" : "text-slate-300"}`} />
            </div>

            <div className="mt-4 flex flex-wrap gap-2 text-xs">
              <span
                className={`rounded-full border px-2.5 py-1 font-medium ${
                  row.runtimeConfigured
                    ? "border-emerald-200 bg-emerald-50 text-emerald-800"
                    : "border-slate-200 bg-slate-50 text-slate-600"
                }`}
              >
                {row.runtimeConfigured ? "Configured" : "Not configured"}
              </span>
              <span className={`rounded-full border px-2.5 py-1 font-medium ${balanceTone(row.balanceAlert)}`}>
                Balance · {row.balanceAlert}
              </span>
              <span className={`rounded-full border px-2.5 py-1 font-medium ${subTone(row.subscriptionAlert)}`}>
                Subscription · {row.subscriptionAlert.replaceAll("_", " ")}
              </span>
            </div>
            <p className="mt-2 text-xs text-slate-500">{row.runtimeDetail}</p>

            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-slate-100 bg-slate-50/80 p-3">
                <div className="flex items-center gap-1.5 text-xs font-medium uppercase tracking-wide text-slate-500">
                  <Wallet className="h-3.5 w-3.5" />
                  Wallet balance
                </div>
                <p className="mt-1 text-xl font-semibold tabular-nums text-slate-900">
                  {money(row.walletBalance, row.walletCurrency)}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  Warn ≤ {money(row.warningThreshold, row.walletCurrency)} · Critical ≤{" "}
                  {money(row.criticalThreshold, row.walletCurrency)}
                </p>
              </div>
              <div className="rounded-xl border border-slate-100 bg-slate-50/80 p-3">
                <div className="flex items-center gap-1.5 text-xs font-medium uppercase tracking-wide text-slate-500">
                  <AlertTriangle className="h-3.5 w-3.5" />
                  Subscription end
                </div>
                <p className="mt-1 text-xl font-semibold tabular-nums text-slate-900">
                  {row.subscriptionEndsOn
                    ? new Date(row.subscriptionEndsOn + "T00:00:00").toLocaleDateString("en-IN", {
                        day: "numeric",
                        month: "short",
                        year: "numeric",
                      })
                    : "Not set"}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {row.daysUntilSubscriptionEnd == null
                    ? "Set renew date after reviewing vendor portal"
                    : row.daysUntilSubscriptionEnd < 0
                      ? `Expired ${Math.abs(row.daysUntilSubscriptionEnd)}d ago`
                      : `${row.daysUntilSubscriptionEnd}d remaining`}
                </p>
                {row.portalUrl ? (
                  <a
                    href={row.portalUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="mt-2 inline-flex items-center gap-1 text-sm font-medium text-teal-800 hover:underline"
                  >
                    Manage / renew <ExternalLink className="h-3.5 w-3.5" />
                  </a>
                ) : null}
              </div>
            </div>

            <div className="mt-4">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Menu / features</p>
              <div className="mt-1.5 flex flex-wrap gap-1.5">
                {(row.menuFeatures || []).map((f) => (
                  <Link
                    key={`${row.serviceKey}-${f.path}-${f.label}`}
                    to={f.path}
                    className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs text-slate-700 hover:border-teal-300 hover:text-teal-800"
                  >
                    {f.label}
                  </Link>
                ))}
              </div>
            </div>

            <div className="mt-3">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Microservices</p>
              <div className="mt-1.5 flex flex-wrap gap-1.5">
                {(row.microservices || []).map((m) => (
                  <span key={m} className="rounded-lg bg-slate-900/5 px-2 py-1 font-mono text-xs text-slate-700">
                    {m}
                  </span>
                ))}
              </div>
            </div>

            {row.notes ? <p className="mt-3 text-xs text-slate-500">Notes: {row.notes}</p> : null}

            <div className="mt-4 flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={() => openEdit(row)}
                className="rounded-xl bg-slate-900 px-3 py-2 text-sm font-medium text-white hover:bg-slate-800"
              >
                Update balance / renew date
              </button>
              {row.docsUrl ? (
                <a
                  href={row.docsUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
                >
                  Docs <ExternalLink className="h-3.5 w-3.5" />
                </a>
              ) : null}
            </div>
          </article>
        ))}
      </div>

      {editing && form ? (
        <div className="fixed inset-0 z-40 flex items-end justify-center bg-slate-900/40 p-4 sm:items-center">
          <form
            onSubmit={onSubmit}
            className="max-h-[90dvh] w-full max-w-lg overflow-y-auto rounded-2xl border border-slate-200 bg-white p-5 shadow-xl"
          >
            <h3 className="text-lg font-semibold text-slate-900">Update · {editing.displayName}</h3>
            <p className="mt-1 text-sm text-slate-500">
              Two balance alerts: Warning and Critical. Subscription end date links to the vendor portal.
            </p>

            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <label className="text-sm">
                <span className="text-slate-600">Wallet balance ({editing.walletCurrency})</span>
                <input
                  type="number"
                  step="0.01"
                  value={form.walletBalance}
                  onChange={(e) => setForm({ ...form, walletBalance: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
                />
              </label>
              <label className="text-sm">
                <span className="text-slate-600">Subscription ends on</span>
                <input
                  type="date"
                  value={form.subscriptionEndsOn}
                  onChange={(e) => setForm({ ...form, subscriptionEndsOn: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
                />
              </label>
              <label className="text-sm">
                <span className="text-slate-600">Warning threshold</span>
                <input
                  type="number"
                  step="0.01"
                  value={form.warningThreshold}
                  onChange={(e) => setForm({ ...form, warningThreshold: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
                />
              </label>
              <label className="text-sm">
                <span className="text-slate-600">Critical threshold</span>
                <input
                  type="number"
                  step="0.01"
                  value={form.criticalThreshold}
                  onChange={(e) => setForm({ ...form, criticalThreshold: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
                />
              </label>
            </div>

            <label className="mt-3 block text-sm">
              <span className="text-slate-600">Portal URL (renew / top-up link)</span>
              <input
                type="url"
                value={form.portalUrl}
                onChange={(e) => setForm({ ...form, portalUrl: e.target.value })}
                className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
              />
            </label>

            <label className="mt-3 block text-sm">
              <span className="text-slate-600">Ops notes</span>
              <textarea
                rows={3}
                value={form.notes}
                onChange={(e) => setForm({ ...form, notes: e.target.value })}
                className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
              />
            </label>

            <div className="mt-5 flex flex-wrap justify-end gap-2">
              <button
                type="button"
                onClick={() => {
                  setEditingKey(null);
                  setForm(null);
                }}
                className="rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={saveMutation.isPending}
                className="inline-flex items-center gap-2 rounded-xl bg-teal-700 px-3 py-2 text-sm font-medium text-white hover:bg-teal-800 disabled:opacity-60"
              >
                <CheckCircle2 className="h-4 w-4" />
                {saveMutation.isPending ? "Saving…" : "Save"}
              </button>
            </div>
          </form>
        </div>
      ) : null}
    </div>
  );
}

function Stat({
  label,
  value,
  hint,
  tone = "neutral",
}: {
  label: string;
  value: string;
  hint: string;
  tone?: "neutral" | "ok" | "warn" | "danger";
}) {
  const cls =
    tone === "danger"
      ? "border-rose-200 bg-rose-50"
      : tone === "warn"
        ? "border-amber-200 bg-amber-50"
        : tone === "ok"
          ? "border-emerald-200 bg-emerald-50"
          : "border-slate-200 bg-white";
  return (
    <div className={`rounded-2xl border p-4 shadow-sm ${cls}`}>
      <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</p>
      <p className="mt-1 text-2xl font-semibold tabular-nums text-slate-900">{value}</p>
      <p className="mt-1 text-xs text-slate-500">{hint}</p>
    </div>
  );
}
