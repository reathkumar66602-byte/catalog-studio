import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Activity, AlertTriangle, Bell, CheckCircle2, RefreshCw, Send, XCircle } from "lucide-react";
import { api } from "../../api/client";

type ServiceHealth = {
  id: number;
  serviceName: string;
  displayName: string;
  healthUrl: string;
  status: string;
  httpStatus?: number | null;
  responseTimeMs?: number | null;
  consecutiveFailures: number;
  lastError?: string | null;
  lastCheckedAt?: string | null;
  lastUpAt?: string | null;
  lastDownAt?: string | null;
};

type MonitoringConfig = {
  id: number;
  enabled: boolean;
  failureThreshold: number;
  alertCooldownMinutes: number;
  errorAlertCooldownMinutes: number;
  emailEnabled: boolean;
  alertEmails: string;
  whatsappEnabled: boolean;
  alertWhatsappNumbers: string;
  mutedServices?: string;
};

type OverviewResponse = {
  services: ServiceHealth[];
  downCount: number;
  openIncidents: number;
  errorsLast24h: number;
  config: MonitoringConfig;
};

type IncidentRow = {
  id: number;
  serviceName: string;
  eventType: string;
  severity: string;
  title: string;
  message?: string | null;
  traceId?: string | null;
  requestPath?: string | null;
  exceptionClass?: string | null;
  stackTrace?: string | null;
  notifiedEmail: boolean;
  notifiedWhatsapp: boolean;
  resolved: boolean;
  resolvedAt?: string | null;
  createdAt: string;
};

type IncidentPage = {
  content: IncidentRow[];
  totalElements: number;
};

export function SystemHealthAdminPage() {
  const qc = useQueryClient();
  const [filterType, setFilterType] = useState<string>("ALL");
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const overviewQuery = useQuery({
    queryKey: ["admin-monitoring-overview"],
    queryFn: async () => (await api.get("/admin/monitoring/overview")).data.data as OverviewResponse,
    refetchInterval: 30000,
  });

  const incidentsQuery = useQuery({
    queryKey: ["admin-monitoring-incidents", filterType],
    queryFn: async () =>
      (await api.get("/admin/monitoring/incidents", { params: { type: filterType, page: 0, size: 50 } })).data
        .data as IncidentPage,
    refetchInterval: 30000,
  });

  const [form, setForm] = useState<MonitoringConfig | null>(null);

  useEffect(() => {
    if (overviewQuery.data?.config && !form) {
      setForm(overviewQuery.data.config);
    }
  }, [overviewQuery.data?.config, form]);

  const checkNowMutation = useMutation({
    mutationFn: async () => (await api.post("/admin/monitoring/check-now")).data.data,
    onSuccess: () => {
      setNotice("Health check completed for all services.");
      qc.invalidateQueries({ queryKey: ["admin-monitoring-overview"] });
      qc.invalidateQueries({ queryKey: ["admin-monitoring-incidents"] });
    },
  });

  const saveConfigMutation = useMutation({
    mutationFn: async (cfg: MonitoringConfig) => (await api.put("/admin/monitoring/config", cfg)).data.data as MonitoringConfig,
    onSuccess: (saved) => {
      setForm(saved);
      setNotice("Alert settings saved.");
      qc.invalidateQueries({ queryKey: ["admin-monitoring-overview"] });
    },
  });

  const testAlertMutation = useMutation({
    mutationFn: async () =>
      (await api.post("/admin/monitoring/test-alert")).data.data as {
        emailSent: boolean;
        whatsappSent: boolean;
        summary: string;
      },
    onSuccess: (res) => {
      setNotice(`Test alert result: ${res.summary}`);
    },
  });

  const resolveMutation = useMutation({
    mutationFn: async (id: number) => (await api.post(`/admin/monitoring/incidents/${id}/resolve`)).data.data,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["admin-monitoring-overview"] });
      qc.invalidateQueries({ queryKey: ["admin-monitoring-incidents"] });
    },
  });

  const overview = overviewQuery.data;
  const incidents = incidentsQuery.data?.content || [];
  const mutedServices = new Set(
    (form?.mutedServices || overview?.config?.mutedServices || "")
      .split(/[,;\s]+/)
      .map((value) => value.trim().toLowerCase())
      .filter(Boolean)
  );

  const statusBadge = (status: string) => {
    switch (status?.toUpperCase()) {
      case "UP":
        return (
          <span className="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-medium text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300">
            <CheckCircle2 className="h-3.5 w-3.5" /> UP
          </span>
        );
      case "DOWN":
        return (
          <span className="inline-flex items-center gap-1 rounded-full bg-red-100 px-2.5 py-0.5 text-xs font-medium text-red-700 dark:bg-red-950/60 dark:text-red-300">
            <XCircle className="h-3.5 w-3.5" /> DOWN
          </span>
        );
      case "DEGRADED":
        return (
          <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-medium text-amber-700 dark:bg-amber-950/60 dark:text-amber-300">
            <AlertTriangle className="h-3.5 w-3.5" /> DEGRADED
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600 dark:bg-slate-800 dark:text-slate-300">
            {status || "UNKNOWN"}
          </span>
        );
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold flex items-center gap-2">
            <Activity className="h-6 w-6 text-indigo-600" /> System Health & Alerts
          </h1>
          <p className="text-sm text-slate-500">
            Live microservice health checks, unhandled 5xx exception alerts, and Email/WhatsApp notification settings.
          </p>
        </div>
        <button
          type="button"
          onClick={() => checkNowMutation.mutate()}
          disabled={checkNowMutation.isPending}
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          <RefreshCw className={`h-4 w-4 ${checkNowMutation.isPending ? "animate-spin" : ""}`} />
          {checkNowMutation.isPending ? "Checking..." : "Check All Now"}
        </button>
      </div>

      {notice && (
        <div className="rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2.5 text-sm text-indigo-800 dark:border-indigo-900 dark:bg-indigo-950/40 dark:text-indigo-200">
          {notice}
        </div>
      )}

      {/* Summary KPIs */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="text-xs uppercase tracking-wide text-slate-500">Services Down</div>
          <div className={`mt-1 text-2xl font-bold ${(overview?.downCount || 0) > 0 ? "text-red-600" : "text-emerald-600"}`}>
            {overview?.downCount ?? 0}
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="text-xs uppercase tracking-wide text-slate-500">Open Incidents</div>
          <div className="mt-1 text-2xl font-bold text-slate-900 dark:text-white">{overview?.openIncidents ?? 0}</div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="text-xs uppercase tracking-wide text-slate-500">Exceptions (Last 24h)</div>
          <div className="mt-1 text-2xl font-bold text-slate-900 dark:text-white">{overview?.errorsLast24h ?? 0}</div>
        </div>
      </div>

      {/* Live Service Cards */}
      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {(overview?.services || []).map((svc) => (
          <div
            key={svc.serviceName}
            className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
          >
            <div className="flex items-center justify-between gap-2">
              <div>
                <div className="font-semibold text-slate-900 dark:text-white">{svc.displayName}</div>
                <div className="text-xs text-slate-500">{svc.serviceName}</div>
              </div>
              <div className="flex items-center gap-2">
                {mutedServices.has(svc.serviceName.toLowerCase()) && (
                  <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600 dark:bg-slate-800 dark:text-slate-300">
                    Alerts muted
                  </span>
                )}
                {statusBadge(svc.status)}
              </div>
            </div>
            <div className="mt-3 grid grid-cols-2 gap-2 text-xs text-slate-600 dark:text-slate-400">
              <div>Latency: {svc.responseTimeMs != null ? `${svc.responseTimeMs} ms` : "—"}</div>
              <div>HTTP: {svc.httpStatus ?? "—"}</div>
              <div>
                Last checked: {svc.lastCheckedAt ? new Date(svc.lastCheckedAt).toLocaleString() : "Never"}
              </div>
              <div>Failures: {svc.consecutiveFailures}</div>
            </div>
            {svc.lastError && (
              <div className="mt-2 rounded-lg bg-red-50 p-2 text-xs text-red-700 dark:bg-red-950/40 dark:text-red-300">
                {svc.lastError}
              </div>
            )}
          </div>
        ))}
      </div>

      {/* Alert Configuration */}
      {form && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold flex items-center gap-2">
              <Bell className="h-5 w-5 text-indigo-600" /> Alert Notification Settings
            </h2>
            <button
              type="button"
              onClick={() => testAlertMutation.mutate()}
              disabled={testAlertMutation.isPending}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              <Send className="h-3.5 w-3.5" />
              {testAlertMutation.isPending ? "Sending..." : "Send Test Alert"}
            </button>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <label className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={form.enabled}
                onChange={(e) => setForm({ ...form, enabled: e.target.checked })}
              />
              Enable automated alerts
            </label>
            <div className="grid grid-cols-3 gap-2">
              <label className="text-xs text-slate-600 dark:text-slate-400">
                Fail threshold
                <input
                  type="number"
                  min={1}
                  max={10}
                  value={form.failureThreshold}
                  onChange={(e) => setForm({ ...form, failureThreshold: Number(e.target.value) || 2 })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-2 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
              <label className="text-xs text-slate-600 dark:text-slate-400">
                Down cooldown (m)
                <input
                  type="number"
                  min={1}
                  value={form.alertCooldownMinutes}
                  onChange={(e) => setForm({ ...form, alertCooldownMinutes: Number(e.target.value) || 30 })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-2 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
              <label className="text-xs text-slate-600 dark:text-slate-400">
                Error cooldown (m)
                <input
                  type="number"
                  min={1}
                  value={form.errorAlertCooldownMinutes}
                  onChange={(e) => setForm({ ...form, errorAlertCooldownMinutes: Number(e.target.value) || 15 })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-2 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-800"
                />
              </label>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <label className="flex items-center gap-2 text-sm font-medium">
                <input
                  type="checkbox"
                  checked={form.emailEnabled}
                  onChange={(e) => setForm({ ...form, emailEnabled: e.target.checked })}
                />
                Email Alerts (Zoho / ZeptoMail)
              </label>
              <input
                type="text"
                value={form.alertEmails}
                onChange={(e) => setForm({ ...form, alertEmails: e.target.value })}
                placeholder="admin@catalogstudio.in, ops@catalogstudio.in"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-800"
              />
            </div>

            <div className="space-y-2">
              <label className="flex items-center gap-2 text-sm font-medium">
                <input
                  type="checkbox"
                  checked={form.whatsappEnabled}
                  onChange={(e) => setForm({ ...form, whatsappEnabled: e.target.checked })}
                />
                WhatsApp Alerts (Meta Cloud API)
              </label>
              <input
                type="text"
                value={form.alertWhatsappNumbers}
                onChange={(e) => setForm({ ...form, alertWhatsappNumbers: e.target.value })}
                placeholder="9198XXXXXXXX, 9197XXXXXXXX"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-800"
              />
            </div>
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium">Muted services</label>
            <input
              type="text"
              value={form.mutedServices || ""}
              onChange={(e) => setForm({ ...form, mutedServices: e.target.value })}
              placeholder="meesho-browser-worker"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-800"
            />
            <p className="text-xs text-slate-500">
              Comma-separated service names that stay on the health board but do not send DOWN, recovery, or error alerts.
            </p>
          </div>

          <div>
            <button
              type="button"
              onClick={() => saveConfigMutation.mutate(form)}
              disabled={saveConfigMutation.isPending}
              className="rounded-xl bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 dark:bg-indigo-600 dark:hover:bg-indigo-700"
            >
              {saveConfigMutation.isPending ? "Saving..." : "Save Alert Settings"}
            </button>
          </div>
        </div>
      )}

      {/* Incident & Exception Log */}
      <div className="rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900 overflow-hidden">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
          <h2 className="font-semibold">Recent Incidents & Exceptions</h2>
          <div className="flex gap-1.5">
            {["ALL", "DOWN", "RECOVERED", "ERROR"].map((t) => (
              <button
                key={t}
                type="button"
                onClick={() => setFilterType(t)}
                className={`rounded-lg px-2.5 py-1 text-xs font-medium ${
                  filterType === t
                    ? "bg-indigo-600 text-white"
                    : "bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
                }`}
              >
                {t}
              </button>
            ))}
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs text-slate-500 dark:bg-slate-800/60">
              <tr>
                <th className="p-3">Time</th>
                <th className="p-3">Service</th>
                <th className="p-3">Type</th>
                <th className="p-3">Details</th>
                <th className="p-3">Notified</th>
                <th className="p-3">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {incidents.length === 0 && (
                <tr>
                  <td colSpan={6} className="p-6 text-center text-slate-500">
                    No incidents or exceptions recorded yet.
                  </td>
                </tr>
              )}
              {incidents.map((inc) => (
                <tr key={inc.id} className="align-top">
                  <td className="p-3 whitespace-nowrap text-xs text-slate-500">
                    {new Date(inc.createdAt).toLocaleString()}
                  </td>
                  <td className="p-3 whitespace-nowrap font-medium">{inc.serviceName}</td>
                  <td className="p-3 whitespace-nowrap">
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                        inc.eventType === "RECOVERED"
                          ? "bg-emerald-100 text-emerald-700"
                          : inc.eventType === "DOWN"
                            ? "bg-red-100 text-red-700"
                            : "bg-amber-100 text-amber-800"
                      }`}
                    >
                      {inc.eventType}
                    </span>
                  </td>
                  <td className="p-3 max-w-md">
                    <div className="font-medium text-slate-900 dark:text-white">{inc.title}</div>
                    {inc.requestPath && <div className="text-xs text-slate-500">Path: {inc.requestPath}</div>}
                    {inc.traceId && <div className="text-xs text-slate-500">Trace: {inc.traceId}</div>}
                    {inc.message && <div className="mt-1 text-xs text-slate-600 dark:text-slate-400">{inc.message}</div>}
                    {inc.stackTrace && (
                      <div className="mt-1">
                        <button
                          type="button"
                          onClick={() => setExpandedId(expandedId === inc.id ? null : inc.id)}
                          className="text-xs font-medium text-indigo-600 hover:underline"
                        >
                          {expandedId === inc.id ? "Hide stack trace" : "View stack trace"}
                        </button>
                        {expandedId === inc.id && (
                          <pre className="mt-2 max-h-60 overflow-auto rounded-lg bg-slate-950 p-2 text-[11px] text-slate-200">
                            {inc.stackTrace}
                          </pre>
                        )}
                      </div>
                    )}
                  </td>
                  <td className="p-3 whitespace-nowrap text-xs text-slate-600 dark:text-slate-400">
                    {inc.notifiedEmail ? "Email " : ""}
                    {inc.notifiedWhatsapp ? "WhatsApp" : ""}
                    {!inc.notifiedEmail && !inc.notifiedWhatsapp ? "—" : ""}
                  </td>
                  <td className="p-3 whitespace-nowrap">
                    {inc.resolved ? (
                      <span className="text-xs text-emerald-600">Resolved</span>
                    ) : (
                      <button
                        type="button"
                        onClick={() => resolveMutation.mutate(inc.id)}
                        className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
                      >
                        Resolve
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
