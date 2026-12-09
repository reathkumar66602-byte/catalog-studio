import { useQuery } from "@tanstack/react-query";
import { api } from "../../api/client";

type AuditRow = {
  id?: number;
  uuid?: string;
  action?: string;
  entityType?: string;
  entityId?: string;
  ipAddress?: string | null;
  metadataJson?: Record<string, unknown> | null;
  createdAt?: string;
  user?: { email?: string; name?: string } | null;
};

type PageResult = {
  content: AuditRow[];
  totalElements: number;
  totalPages: number;
  number: number;
};

export function AuditLogsAdminPage() {
  const { data, isLoading, isError } = useQuery({
    queryKey: ["admin-audit-logs"],
    queryFn: async () => (await api.get("/admin/audit-logs", { params: { page: 0, size: 100 } })).data.data as PageResult,
  });

  const rows = data?.content || [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Audit logs</h1>
        <p className="text-slate-500">
          Auth and admin actions recorded for compliance review. Extend coverage as more domains emit audit events.
        </p>
      </div>
      {isLoading && <p className="text-sm text-slate-500">Loading…</p>}
      {isError && <p className="text-sm text-red-600">Could not load audit logs.</p>}
      <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-slate-500 dark:bg-slate-800/60">
            <tr>
              <th className="p-3">When</th>
              <th>User</th>
              <th>Action</th>
              <th>Entity</th>
              <th>IP</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row, index) => (
              <tr key={row.uuid || row.id || index} className="border-t border-slate-100 dark:border-slate-800">
                <td className="p-3 whitespace-nowrap text-slate-600">
                  {row.createdAt ? new Date(row.createdAt).toLocaleString() : "—"}
                </td>
                <td>{row.user?.email || row.user?.name || "—"}</td>
                <td className="font-medium">{row.action || "—"}</td>
                <td>
                  {[row.entityType, row.entityId].filter(Boolean).join(" · ") || "—"}
                </td>
                <td>{row.ipAddress || "—"}</td>
              </tr>
            ))}
            {!isLoading && rows.length === 0 && (
              <tr>
                <td colSpan={5} className="p-6 text-center text-slate-500">
                  No audit events yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {data && (
        <p className="text-xs text-slate-500">
          Showing {rows.length} of {data.totalElements} events
        </p>
      )}
    </div>
  );
}
