import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useMemo, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";

type PageResult<T> = { content: T[]; totalElements: number };
type StoreUser = { id: string; email?: string | null; name?: string | null; role: string; status: string };
type AdminStore = {
  storeNumber: number;
  storeName: string;
  storeEmail?: string | null;
  gstin?: string | null;
  status: string;
  ownerEmail?: string | null;
  staffSeatLimit: number;
  staffUsed: number;
  users: StoreUser[];
};
type SeatRequest = {
  id: string;
  storeNumber: number;
  storeName: string;
  storeEmail?: string | null;
  ownerEmail?: string | null;
  extraSeats: number;
  note?: string | null;
  status: string;
  amountInr?: number | null;
  paymentOrderId?: string | null;
  paymentExpiresAt?: string | null;
  paidAt?: string | null;
  createdAt: string;
};

const OPEN = ["PENDING", "CONTACTED", "PAYMENT_SENT"];

export function StoreSeatsAdminPage() {
  const qc = useQueryClient();
  const [q, setQ] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [message, setMessage] = useState("Please reply to this email so we can confirm extra staff seats and share a payment link.");
  const [quote, setQuote] = useState<Record<string, { amount: string; description: string; expiryHours: string; extraEmails: string; sendOwner: boolean; sendStore: boolean }>>({});
  const [limitByStore, setLimitByStore] = useState<Record<number, string>>({});
  const [grantByStore, setGrantByStore] = useState<Record<number, string>>({});
  const [notice, setNotice] = useState("");

  const stores = useQuery({
    queryKey: ["admin-wholesale-stores", q],
    queryFn: async () =>
      (await api.get("/wholesale/admin/stores", { params: { q: q || undefined, page: 0, size: 50 } })).data
        .data as PageResult<AdminStore>,
  });
  const requests = useQuery({
    queryKey: ["admin-seat-requests", statusFilter],
    queryFn: async () =>
      (
        await api.get("/wholesale/admin/seat-requests", {
          params: { status: statusFilter === "ALL" ? undefined : statusFilter, page: 0, size: 50 },
        })
      ).data.data as PageResult<SeatRequest>,
  });

  const contact = useMutation({
    mutationFn: (id: string) => api.post(`/admin/store-seats/requests/${id}/contact`, { message }),
    onSuccess: async () => {
      setNotice("Contact email sent to the store.");
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const payLink = useMutation({
    mutationFn: (id: string) => {
      const form = quote[id] || emptyQuote();
      return api.post(`/admin/store-seats/requests/${id}/payment-link`, {
        amountInr: Number(form.amount || 0),
        mailDescription: form.description,
        expiryHours: Number(form.expiryHours || 48),
        sendToOwnerEmail: form.sendOwner,
        sendToStoreEmail: form.sendStore,
        extraEmails: form.extraEmails
          .split(/[,;\s]+/)
          .map((value) => value.trim())
          .filter(Boolean),
      });
    },
    onSuccess: async (res) => {
      const data = res.data.data as { payLink?: string; recipients?: string[] };
      setNotice(`Payment link emailed to ${(data.recipients || []).join(", ") || "the store"}: ${data.payLink || ""}`);
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const refreshPay = useMutation({
    mutationFn: (orderId: string) => api.post(`/admin/store-seats/payments/${encodeURIComponent(orderId)}/refresh`),
    onSuccess: async (res) => {
      const data = res.data.data as { status?: string };
      setNotice(data.status === "PAID" ? "Payment confirmed. Apply seats to the store." : `Payment status: ${data.status || "unknown"}`);
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const applySeats = useMutation({
    mutationFn: (id: string) => api.post(`/admin/store-seats/requests/${id}/apply-seats`),
    onSuccess: async () => {
      setNotice("Extra staff seats applied to the store.");
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
      await qc.invalidateQueries({ queryKey: ["admin-wholesale-stores"] });
    },
  });
  const reject = useMutation({
    mutationFn: (id: string) => api.post(`/admin/store-seats/requests/${id}/reject`, { adminNote: "Rejected by admin" }),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const redeemGrant = useMutation({
    mutationFn: (store: AdminStore) =>
      api.post(`/wholesale/admin/stores/${store.storeNumber}/vault/break-glass`, {
        grantCode: (grantByStore[store.storeNumber] || "").trim(),
      }),
    onSuccess: async () => {
      setNotice("Support grant accepted. This store stays unlocked until the grant expires. Ask the owner to rotate the bill key afterwards.");
    },
  });
  const updateLimit = useMutation({
    mutationFn: (store: AdminStore) =>
      api.put(`/wholesale/admin/stores/${store.storeNumber}/seat-limit`, {
        staffSeatLimit: Number(limitByStore[store.storeNumber] || store.staffSeatLimit),
      }),
    onSuccess: async () => {
      setNotice("Store seat limit updated.");
      await qc.invalidateQueries({ queryKey: ["admin-wholesale-stores"] });
    },
  });

  const rows = requests.data?.content || [];
  const paidPending = useMemo(() => rows.filter((row) => row.status === "PAID").length, [rows]);

  function formFor(id: string) {
    return quote[id] || emptyQuote();
  }

  function patchQuote(id: string, patch: Partial<ReturnType<typeof emptyQuote>>) {
    setQuote((prev) => ({ ...prev, [id]: { ...formFor(id), ...patch } }));
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">Supplier stores and staff seats</h1>
        <p className="mt-1 text-sm text-slate-500">
          Default is 3 staff users per store. Review extra-seat requests, quote the amount, email a payment link, then
          apply seats after payment is confirmed.
        </p>
        {paidPending > 0 && (
          <p className="mt-2 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-950">
            {paidPending} paid request(s) waiting for seats to be applied.
          </p>
        )}
      </div>
      {notice && <p className="rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-900">{notice}</p>}
      {(contact.isError || payLink.isError || refreshPay.isError || applySeats.isError || reject.isError || updateLimit.isError || redeemGrant.isError) && (
        <p className="text-sm text-red-600">
          {apiErrorMessage(
            contact.error || payLink.error || refreshPay.error || applySeats.error || reject.error || updateLimit.error || redeemGrant.error,
          )}
        </p>
      )}

      <section className="space-y-3">
        <div className="flex flex-wrap items-end gap-2">
          <h2 className="text-lg font-semibold">Extra seat requests</h2>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border px-3 py-2 text-sm"
          >
            <option value="ALL">All statuses</option>
            <option value="PENDING">Pending</option>
            <option value="CONTACTED">Contacted</option>
            <option value="PAYMENT_SENT">Payment sent</option>
            <option value="PAID">Paid — seats pending</option>
            <option value="FULFILLED">Fulfilled</option>
            <option value="REJECTED">Rejected</option>
            <option value="EXPIRED">Expired</option>
          </select>
        </div>
        <label className="block text-sm">
          Contact email message to store
          <textarea
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
            rows={3}
          />
        </label>
        <div className="space-y-3">
          {rows.map((row) => {
            const form = formFor(row.id);
            return (
              <div key={row.id} className="rounded-2xl border bg-white p-4 text-sm dark:border-slate-800 dark:bg-slate-900">
                <p className="font-semibold">
                  Store #{row.storeNumber} · {row.storeName}
                </p>
                <p className="text-slate-500">
                  Owner: {row.ownerEmail || "—"} · Store: {row.storeEmail || "—"} · Extra seats: {row.extraSeats} ·{" "}
                  {row.status === "PAID" ? "Paid — seats pending" : row.status}
                </p>
                {row.note && <p className="mt-1 text-slate-600">{row.note}</p>}
                {row.amountInr != null && (
                  <p className="mt-1 text-slate-600">
                    Quoted ₹{Number(row.amountInr).toLocaleString("en-IN")}
                    {row.paymentOrderId ? ` · ${row.paymentOrderId}` : ""}
                    {row.paymentExpiresAt ? ` · expires ${new Date(row.paymentExpiresAt).toLocaleString("en-IN")}` : ""}
                  </p>
                )}
                {OPEN.includes(row.status) ? (
                  <div className="mt-3 space-y-3">
                    <button
                      type="button"
                      onClick={() => contact.mutate(row.id)}
                      className="rounded-lg border px-3 py-1.5 text-xs font-semibold"
                    >
                      Email store
                    </button>
                    <div className="grid gap-2 md:grid-cols-2">
                      <label className="block text-xs">
                        Amount to collect (₹, GST included)
                        <input
                          type="number"
                          min={1}
                          value={form.amount}
                          onChange={(e) => patchQuote(row.id, { amount: e.target.value })}
                          className="mt-1 w-full rounded-lg border px-2 py-1.5 text-xs"
                        />
                      </label>
                      <label className="block text-xs">
                        Payment link expiry (hours)
                        <input
                          type="number"
                          min={1}
                          max={168}
                          value={form.expiryHours}
                          onChange={(e) => patchQuote(row.id, { expiryHours: e.target.value })}
                          className="mt-1 w-full rounded-lg border px-2 py-1.5 text-xs"
                        />
                      </label>
                    </div>
                    <label className="block text-xs">
                      Mail description
                      <textarea
                        value={form.description}
                        onChange={(e) => patchQuote(row.id, { description: e.target.value })}
                        className="mt-1 w-full rounded-lg border px-2 py-1.5 text-xs"
                        rows={2}
                      />
                    </label>
                    <div className="flex flex-wrap gap-4 text-xs">
                      <label className="flex items-center gap-2">
                        <input
                          type="checkbox"
                          checked={form.sendOwner}
                          onChange={(e) => patchQuote(row.id, { sendOwner: e.target.checked })}
                        />
                        Send to store owner email
                      </label>
                      <label className="flex items-center gap-2">
                        <input
                          type="checkbox"
                          checked={form.sendStore}
                          onChange={(e) => patchQuote(row.id, { sendStore: e.target.checked })}
                        />
                        Send to store email
                      </label>
                    </div>
                    <label className="block text-xs">
                      Other email IDs (optional, comma separated)
                      <input
                        value={form.extraEmails}
                        onChange={(e) => patchQuote(row.id, { extraEmails: e.target.value })}
                        placeholder="accounts@example.com"
                        className="mt-1 w-full rounded-lg border px-2 py-1.5 text-xs"
                      />
                    </label>
                    <div className="flex flex-wrap gap-2">
                      <button
                        type="button"
                        onClick={() => payLink.mutate(row.id)}
                        className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white"
                      >
                        Send payment link
                      </button>
                      {row.paymentOrderId && (
                        <button
                          type="button"
                          onClick={() => refreshPay.mutate(row.paymentOrderId || "")}
                          className="rounded-lg border px-3 py-1.5 text-xs font-semibold"
                        >
                          Refresh payment
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => reject.mutate(row.id)}
                        className="rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700"
                      >
                        Reject
                      </button>
                    </div>
                  </div>
                ) : null}
                {row.status === "PAID" ? (
                  <div className="mt-3 flex flex-wrap gap-2">
                    {row.paymentOrderId && (
                      <button
                        type="button"
                        onClick={() => refreshPay.mutate(row.paymentOrderId || "")}
                        className="rounded-lg border px-3 py-1.5 text-xs font-semibold"
                      >
                        Refresh payment
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => applySeats.mutate(row.id)}
                      className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white"
                    >
                      Apply seats
                    </button>
                  </div>
                ) : null}
              </div>
            );
          })}
          {!requests.isLoading && rows.length === 0 && (
            <p className="text-sm text-slate-500">No extra-seat requests yet.</p>
          )}
        </div>
      </section>

      <section className="space-y-3">
        <div className="flex flex-wrap items-end gap-2">
          <h2 className="text-lg font-semibold">All stores and users</h2>
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search store number, name, email, GSTIN"
            className="rounded-xl border px-3 py-2 text-sm"
          />
        </div>
        {(stores.data?.content || []).map((store) => (
          <div key={store.storeNumber} className="rounded-2xl border bg-white p-4 text-sm dark:border-slate-800 dark:bg-slate-900">
            <p className="font-semibold">
              Store #{store.storeNumber} · {store.storeName}
            </p>
            <p className="text-slate-500">
              {store.storeEmail || store.ownerEmail || "—"} · {store.status} · staff {store.staffUsed}/{store.staffSeatLimit}
              {store.gstin ? ` · ${store.gstin}` : ""}
            </p>
            <ul className="mt-2 space-y-1 text-xs text-slate-600">
              {(store.users || []).map((user) => (
                <li key={user.id}>
                  {user.name || "—"} · {user.email || "—"} · {user.role} · {user.status}
                </li>
              ))}
            </ul>
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <input
                type="number"
                min={1}
                value={limitByStore[store.storeNumber] ?? String(store.staffSeatLimit)}
                onChange={(e) => setLimitByStore((prev) => ({ ...prev, [store.storeNumber]: e.target.value }))}
                className="w-24 rounded-lg border px-2 py-1.5 text-xs"
              />
              <button
                type="button"
                onClick={() => updateLimit.mutate(store)}
                className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white"
              >
                Increase / update seats
              </button>
            </div>
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <input
                value={grantByStore[store.storeNumber] || ""}
                onChange={(e) => setGrantByStore((prev) => ({ ...prev, [store.storeNumber]: e.target.value }))}
                placeholder="Owner support grant code"
                className="min-w-[16rem] flex-1 rounded-lg border px-2 py-1.5 text-xs"
                autoComplete="off"
              />
              <button
                type="button"
                onClick={() => redeemGrant.mutate(store)}
                disabled={redeemGrant.isPending || !(grantByStore[store.storeNumber] || "").trim()}
                className="rounded-lg border px-3 py-1.5 text-xs font-semibold disabled:opacity-50"
              >
                Redeem support grant
              </button>
            </div>
          </div>
        ))}
      </section>
    </div>
  );
}

function emptyQuote() {
  return {
    amount: "",
    description: "Please pay this amount so we can add the extra staff users to your store.",
    expiryHours: "48",
    extraEmails: "",
    sendOwner: true,
    sendStore: true,
  };
}
