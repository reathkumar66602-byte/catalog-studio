import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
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
  extraSeats: number;
  note?: string | null;
  status: string;
  amountInr?: number | null;
  paymentOrderId?: string | null;
  createdAt: string;
};

export function StoreSeatsAdminPage() {
  const qc = useQueryClient();
  const [q, setQ] = useState("");
  const [message, setMessage] = useState("Please reply to this email so we can confirm extra staff seats and share a payment link.");
  const [amountById, setAmountById] = useState<Record<string, string>>({});
  const [limitByStore, setLimitByStore] = useState<Record<number, string>>({});
  const [notice, setNotice] = useState("");

  const stores = useQuery({
    queryKey: ["admin-wholesale-stores", q],
    queryFn: async () =>
      (await api.get("/wholesale/admin/stores", { params: { q: q || undefined, page: 0, size: 50 } })).data
        .data as PageResult<AdminStore>,
  });
  const requests = useQuery({
    queryKey: ["admin-seat-requests"],
    queryFn: async () =>
      (await api.get("/wholesale/admin/seat-requests", { params: { page: 0, size: 50 } })).data.data as PageResult<SeatRequest>,
  });

  const contact = useMutation({
    mutationFn: (id: string) => api.post(`/admin/store-seats/requests/${id}/contact`, { message }),
    onSuccess: async () => {
      setNotice("Contact email sent to the store.");
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const payLink = useMutation({
    mutationFn: (id: string) =>
      api.post(`/admin/store-seats/requests/${id}/payment-link`, { amountInr: Number(amountById[id] || 0) }),
    onSuccess: async (res) => {
      const data = res.data.data as { payLink?: string; email?: string };
      setNotice(`Payment link emailed to ${data.email || "the store"}: ${data.payLink || ""}`);
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
    },
  });
  const reject = useMutation({
    mutationFn: (id: string) => api.post(`/wholesale/admin/seat-requests/${id}/reject`, { adminNote: "Rejected by admin" }),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["admin-seat-requests"] });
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

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">Supplier stores and staff seats</h1>
        <p className="mt-1 text-sm text-slate-500">
          Default is 3 staff users per store. Review extra-seat requests, email the store, and send a 48-hour payment link.
        </p>
      </div>
      {notice && <p className="rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-900">{notice}</p>}
      {(contact.isError || payLink.isError || reject.isError || updateLimit.isError) && (
        <p className="text-sm text-red-600">
          {apiErrorMessage(contact.error || payLink.error || reject.error || updateLimit.error)}
        </p>
      )}

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Extra seat requests</h2>
        <label className="block text-sm">
          Email message to store
          <textarea
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
            rows={3}
          />
        </label>
        <div className="space-y-3">
          {(requests.data?.content || []).map((row) => (
            <div key={row.id} className="rounded-2xl border bg-white p-4 text-sm dark:border-slate-800 dark:bg-slate-900">
              <p className="font-semibold">
                Store #{row.storeNumber} · {row.storeName}
              </p>
              <p className="text-slate-500">
                Email: {row.storeEmail || "—"} · Extra seats: {row.extraSeats} · {row.status}
              </p>
              {row.note && <p className="mt-1 text-slate-600">{row.note}</p>}
              {["PENDING", "CONTACTED", "PAYMENT_SENT"].includes(row.status) ? (
                <div className="mt-3 flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => contact.mutate(row.id)}
                    className="rounded-lg border px-3 py-1.5 text-xs font-semibold"
                  >
                    Email store
                  </button>
                  <input
                    type="number"
                    min={1}
                    placeholder="Amount ₹"
                    value={amountById[row.id] || ""}
                    onChange={(e) => setAmountById((prev) => ({ ...prev, [row.id]: e.target.value }))}
                    className="w-28 rounded-lg border px-2 py-1.5 text-xs"
                  />
                  <button
                    type="button"
                    onClick={() => payLink.mutate(row.id)}
                    className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white"
                  >
                    Send 48h payment link
                  </button>
                  <button
                    type="button"
                    onClick={() => reject.mutate(row.id)}
                    className="rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700"
                  >
                    Reject
                  </button>
                </div>
              ) : null}
            </div>
          ))}
          {!requests.isLoading && (requests.data?.content || []).length === 0 && (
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
          </div>
        ))}
      </section>
    </div>
  );
}
