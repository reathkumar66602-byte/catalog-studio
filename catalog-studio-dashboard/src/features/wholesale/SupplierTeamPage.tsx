import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { StoreLifecycleBanner } from "./StoreLifecycleBanner";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";
import { formatDateTime, type StoreMember, type WholesaleStore } from "./wholesale";

const ROLES = [
  { value: "MANAGER", label: "Store manager", help: "Products, inventory, orders, bills, coupons, khata" },
  { value: "BILLING", label: "Billing clerk", help: "Orders and bills only" },
  { value: "INVENTORY", label: "Inventory clerk", help: "Products, stock, khata — no billing" },
];

export function SupplierTeamPage() {
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();
  const [email, setEmail] = useState("");
  const [role, setRole] = useState("BILLING");
  const [confirmRemove, setConfirmRemove] = useState<StoreMember | null>(null);
  const [message, setMessage] = useState("");
  const [extraSeats, setExtraSeats] = useState("1");
  const [seatNote, setSeatNote] = useState("");

  const store = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () => ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
  });

  const team = useQuery({
    queryKey: ["ws-supplier-team"],
    enabled: Boolean(store.data && !store.data.dataHidden),
    queryFn: async () => ((await api.get("/wholesale/supplier/team")).data.data as StoreMember[]) ?? [],
  });
  const quota = useQuery({
    queryKey: ["ws-supplier-team-quota"],
    enabled: Boolean(store.data && !store.data.dataHidden && store.data.memberRole === "OWNER"),
    queryFn: async () =>
      (await api.get("/wholesale/supplier/team/quota")).data.data as {
        storeNumber: number;
        staffSeatLimit: number;
        staffUsed: number;
        staffRemaining: number;
        openRequest?: { status: string; extraSeats: number; paymentOrderId?: string | null } | null;
      },
  });
  const seatRequest = useMutation({
    mutationFn: async () =>
      api.post("/wholesale/supplier/team/seat-requests", {
        extraSeats: Number(extraSeats),
        note: seatNote.trim() || null,
      }),
    onSuccess: async () => {
      setMessage("Extra seat request sent. Admin will email a payment link after quoting the amount.");
      await qc.invalidateQueries({ queryKey: ["ws-supplier-team-quota"] });
    },
  });

  const invite = useMutation({
    mutationFn: async () =>
      (await api.post("/wholesale/supplier/team", { email: email.trim(), role })).data.data as StoreMember,
    onSuccess: () => {
      setEmail("");
      setMessage("Invitation email sent. They should set a password and then sign in.");
      void qc.invalidateQueries({ queryKey: ["ws-supplier-team"] });
      void qc.invalidateQueries({ queryKey: ["ws-supplier-team-quota"] });
    },
  });

  const updateRole = useMutation({
    mutationFn: async (payload: { id: string; role: string }) =>
      (await api.put(`/wholesale/supplier/team/${payload.id}`, { role: payload.role })).data.data as StoreMember,
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["ws-supplier-team"] }),
  });

  const remove = useMutation({
    mutationFn: async (id: string) => {
      await api.delete(`/wholesale/supplier/team/${id}`);
    },
    onSuccess: () => {
      setConfirmRemove(null);
      setMessage("Team member removed.");
      void qc.invalidateQueries({ queryKey: ["ws-supplier-team"] });
      void qc.invalidateQueries({ queryKey: ["ws-supplier-team-quota"] });
    },
  });

  if (store.isLoading) {
    return <p className="text-sm text-slate-500">Loading store…</p>;
  }

  if (!store.data) {
    return (
      <div className="mx-auto max-w-2xl space-y-3 rounded-2xl border border-slate-200 bg-white p-6 text-sm shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <p className="text-lg font-semibold text-slate-900 dark:text-slate-100">Open a supplier store to manage your team</p>
        <p className="text-slate-600 dark:text-slate-400">
          Invite staff and assign billing or inventory access after your store is set up.
        </p>
        <Link to="/supplier/store" className="inline-block rounded-xl bg-teal-700 px-4 py-2.5 font-semibold text-white hover:bg-teal-800">
          Open store setup
        </Link>
      </div>
    );
  }

  if (store.data.dataHidden) {
    return <StoreLifecycleBanner store={store.data} />;
  }

  if (store.data.memberRole && store.data.memberRole !== "OWNER") {
    return (
      <div className="rounded-2xl border border-slate-200 bg-white p-6 text-sm dark:border-slate-800 dark:bg-slate-900">
        Only the store owner can manage team access.
      </div>
    );
  }

  function onInvite(e: FormEvent) {
    e.preventDefault();
    setMessage("");
    invite.mutate();
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Store team</h1>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          Invite staff by email. They inherit your supplier plan for this store only, with the role you assign.
          Default limit is 3 staff users. The owner is not counted.
        </p>
        {quota.data && (
          <p className="mt-2 text-sm font-medium text-teal-800">
            Store #{quota.data.storeNumber} · staff {quota.data.staffUsed}/{quota.data.staffSeatLimit}
            {quota.data.staffRemaining === 0 ? " · limit reached" : ` · ${quota.data.staffRemaining} seat(s) left`}
          </p>
        )}
      </div>

      <StoreLifecycleBanner store={store.data} />
      {planReadOnly && <PlanReadOnlyBanner />}

      <form
        onSubmit={onInvite}
        className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900"
      >
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Invite by email</h2>
        <div className="mt-3 grid gap-3 md:grid-cols-[1fr_220px_auto]">
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="user@example.com"
            disabled={Boolean(store.data.readOnly) || planReadOnly}
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
          <select
            value={role}
            onChange={(e) => setRole(e.target.value)}
            disabled={Boolean(store.data.readOnly) || planReadOnly}
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          >
            {ROLES.map((r) => (
              <option key={r.value} value={r.value}>
                {r.label}
              </option>
            ))}
          </select>
          <button
            type="submit"
            disabled={invite.isPending || Boolean(store.data.readOnly) || planReadOnly || quota.data?.staffRemaining === 0}
            className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
          >
            {invite.isPending ? "Sending…" : "Send invite"}
          </button>
        </div>
        <p className="mt-2 text-xs text-slate-500">{ROLES.find((r) => r.value === role)?.help}</p>
        {invite.isError && <p className="mt-2 text-sm text-red-600">{apiErrorMessage(invite.error)}</p>}
        {message && <p className="mt-2 text-sm text-teal-800">{message}</p>}
      </form>

      {!planReadOnly && quota.data?.staffRemaining === 0 && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            seatRequest.mutate();
          }}
          className="rounded-2xl border border-amber-200 bg-amber-50 p-5"
        >
          <h2 className="text-sm font-semibold uppercase tracking-wide text-amber-900">Request extra staff users</h2>
          <p className="mt-1 text-sm text-amber-950">
            This store already has the included staff users. Raise a request for extra users. Admin will email a payment
            link for store #{quota.data.storeNumber}. After payment, admin adds the extra seats.
          </p>
          {quota.data.openRequest ? (
            <p className="mt-3 text-sm font-medium text-amber-950">
              Open request: {quota.data.openRequest.extraSeats} seat(s) · {quota.data.openRequest.status}
              {quota.data.openRequest.paymentOrderId ? (
                <>
                  {" "}
                  ·{" "}
                  <a className="underline" href={`/supplier/seat-pay?order_id=${encodeURIComponent(quota.data.openRequest.paymentOrderId)}`}>
                    Open payment link
                  </a>
                </>
              ) : null}
            </p>
          ) : (
            <div className="mt-3 grid gap-3 md:grid-cols-[120px_1fr_auto]">
              <input
                type="number"
                min={1}
                max={50}
                value={extraSeats}
                onChange={(e) => setExtraSeats(e.target.value)}
                className="rounded-xl border border-amber-200 px-3 py-2 text-sm"
              />
              <input
                value={seatNote}
                onChange={(e) => setSeatNote(e.target.value)}
                placeholder="Why you need extra users"
                className="rounded-xl border border-amber-200 px-3 py-2 text-sm"
              />
              <button
                type="submit"
                disabled={seatRequest.isPending}
                className="rounded-xl bg-amber-800 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {seatRequest.isPending ? "Sending…" : "Raise request"}
              </button>
            </div>
          )}
          {seatRequest.isError && <p className="mt-2 text-sm text-red-600">{apiErrorMessage(seatRequest.error)}</p>}
        </form>
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
        <table className="w-full min-w-[720px] text-left text-sm">
          <thead className="bg-slate-50 text-xs text-slate-500 dark:bg-slate-800/80">
            <tr>
              <th className="px-3 py-3">Member</th>
              <th>Role</th>
              <th>Status</th>
              <th>Invited</th>
              <th className="text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {(team.data || []).map((member) => (
              <tr key={member.id} className="border-t border-slate-100 dark:border-slate-800">
                <td className="px-3 py-3">
                  <p className="font-medium">{member.name || "—"}</p>
                  <p className="text-xs text-slate-500">{member.email || "—"}</p>
                </td>
                <td>
                  {member.role === "OWNER" ? (
                    <span className="text-xs font-semibold uppercase text-teal-800">Owner</span>
                  ) : (
                    <select
                      value={member.role}
                      disabled={Boolean(store.data?.readOnly) || planReadOnly || updateRole.isPending}
                      onChange={(e) => updateRole.mutate({ id: member.id, role: e.target.value })}
                      className="rounded-lg border border-slate-200 px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                    >
                      {ROLES.map((r) => (
                        <option key={r.value} value={r.value}>
                          {r.label}
                        </option>
                      ))}
                    </select>
                  )}
                </td>
                <td>
                  <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-semibold dark:bg-slate-800">
                    {member.status}
                  </span>
                </td>
                <td className="text-xs text-slate-500">{member.invitedAt ? formatDateTime(member.invitedAt) : "—"}</td>
                <td className="px-3 text-right">
                  {member.role !== "OWNER" && (
                    <button
                      type="button"
                      disabled={Boolean(store.data?.readOnly) || planReadOnly}
                      onClick={() => setConfirmRemove(member)}
                      className="text-xs font-semibold text-red-700 hover:underline disabled:opacity-50"
                    >
                      Remove
                    </button>
                  )}
                </td>
              </tr>
            ))}
            {!team.isLoading && (team.data || []).length === 0 && (
              <tr>
                <td colSpan={5} className="px-3 py-8 text-center text-slate-500">
                  No team members yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {confirmRemove && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl dark:bg-slate-900">
            <h3 className="text-lg font-semibold">Remove team member?</h3>
            <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">
              {confirmRemove.email || confirmRemove.name} will lose access to this store immediately. This does not
              delete their Catalog Studio account.
            </p>
            {remove.isError && <p className="mt-2 text-sm text-red-600">{apiErrorMessage(remove.error)}</p>}
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmRemove(null)}
                className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={remove.isPending}
                onClick={() => remove.mutate(confirmRemove.id)}
                className="rounded-xl bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800 disabled:opacity-50"
              >
                {remove.isPending ? "Removing…" : "Remove access"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
