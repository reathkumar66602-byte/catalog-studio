import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, apiErrorMessage } from "../../api/client";
import { AdminDialog } from "./AdminDialog";
import { AdminTableBar, SortHeader, StatusBadge } from "./AdminTableBar";
import { CampaignPanel } from "./CampaignPanel";
import type { AdminUserRow, PageResult, PlanOption } from "./adminTypes";
import { cycleUnit, planTitle } from "../subscription/planDisplay";
import { useI18n } from "../../i18n/LanguageProvider";

type PendingAction = {
  row: AdminUserRow;
  action: "ACTIVATE" | "DEACTIVATE" | "CHANGE_PLAN" | "DISABLE_PROFILE" | "ENABLE_PROFILE";
  plan: string;
  reference: string;
};

export function UsersAdminPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [accessFilter, setAccessFilter] = useState("ALL");
  const [page, setPage] = useState(0);
  const [sort, setSort] = useState("createdAt,desc");
  const [drafts, setDrafts] = useState<Record<string, { plan: string; reference: string }>>({});
  const [message, setMessage] = useState("");
  const [pending, setPending] = useState<PendingAction | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebounced(query.trim());
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  const list = useQuery({
    queryKey: ["admin-users", debounced, accessFilter, page, sort],
    queryFn: async () =>
      (
        await api.get("/admin/workspace/users", {
          params: { q: debounced || undefined, accessFilter, page, size: 20, sort },
        })
      ).data.data as PageResult<AdminUserRow>,
  });
  const plans = useQuery({
    queryKey: ["plans"],
    queryFn: async () => (await api.get("/subscriptions/plans")).data.data as PlanOption[],
  });

  const paidPlans = useMemo(
    () => (plans.data || []).filter((plan) => plan.name !== "FREE"),
    [plans.data],
  );

  const action = useMutation({
    mutationFn: async (payload: {
      id: string;
      action: PendingAction["action"];
      planName: string;
      reference?: string;
    }) => {
      if (payload.action === "DISABLE_PROFILE") {
        await api.post(`/admin/users/${payload.id}/disable`);
        return payload.action;
      }
      if (payload.action === "ENABLE_PROFILE") {
        await api.post(`/admin/users/${payload.id}/enable`);
        return payload.action;
      }
      await api.put(`/admin/workspace/users/${payload.id}/subscription`, {
        action: payload.action,
        planName: payload.planName,
        reference: payload.reference,
      });
      return payload.action;
    },
    onSuccess: async (doneAction) => {
      setPending(null);
      setMessage(
        doneAction === "ACTIVATE"
          ? "Plan activated. The seller workspace is open and an activation row was added to the payment ledger."
          : doneAction === "DEACTIVATE"
            ? "Workspace locked. This seller will be asked to recharge."
            : doneAction === "DISABLE_PROFILE"
              ? "Profile disabled. This seller cannot sign in until you enable the profile again."
              : doneAction === "ENABLE_PROFILE"
                ? "Profile enabled. The seller can sign in again."
            : "Plan switched. Access dates are unchanged and a plan-change record was added to Transactions.",
      );
      await qc.invalidateQueries({ queryKey: ["admin-users"] });
    },
  });

  const rows = list.data?.content || [];

  function draftFor(row: AdminUserRow) {
    return drafts[row.id] || { plan: row.plan && row.plan !== "NONE" ? row.plan : paidPlans[0]?.name || "BASIC", reference: "" };
  }

  function openAction(row: AdminUserRow, nextAction: PendingAction["action"]) {
    const draft = draftFor(row);
    setMessage("");
    action.reset();
    setPending({ row, action: nextAction, plan: draft.plan, reference: draft.reference });
  }

  function confirmPending() {
    if (!pending) return;
    if (pending.action === "DISABLE_PROFILE" || pending.action === "ENABLE_PROFILE") {
      action.mutate({
        id: pending.row.id,
        action: pending.action,
        planName: "",
      });
      return;
    }
    const apiAction = pending.action === "CHANGE_PLAN" && !pending.row.accessEntitled ? "ACTIVATE" : pending.action;
    action.mutate({
      id: pending.row.id,
      action: apiAction,
      // Deactivate locks the current subscription; plan dropdown must not gate the request.
      planName: apiAction === "DEACTIVATE" ? "" : pending.plan,
      reference: pending.reference || undefined,
    });
  }

  const dialog = dialogCopy(pending);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">{t("admin.users.title")}</h1>
        <p className="mt-1 text-sm text-slate-500">{t("admin.users.subtitle")}</p>
      </div>

      <CampaignPanel />

      <label className="inline-block text-sm">
        <span className="mb-1 block text-slate-500">Access filter</span>
        <select
          value={accessFilter}
          onChange={(event) => {
            setAccessFilter(event.target.value);
            setPage(0);
          }}
          className="rounded-xl border border-slate-200 px-3 py-2"
        >
          <option value="ALL">All users</option>
          <option value="PAID">Active paid</option>
          <option value="TRIAL">Trial active</option>
          <option value="EXPIRED">Expired / needs recharge</option>
          <option value="DEACTIVATED">Profile disabled</option>
        </select>
      </label>

      <AdminTableBar
        query={query}
        onQuery={setQuery}
        page={page}
        totalPages={list.data?.totalPages || 0}
        totalElements={list.data?.totalElements || 0}
        onPage={setPage}
        noun="users"
      />
      {message && <p className="text-sm text-teal-800">{message}</p>}
      {action.isError && <p className="text-sm text-red-600">{apiErrorMessage(action.error)}</p>}
      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
        <table className="w-full min-w-[1240px] text-left text-sm">
          <thead className="bg-slate-50 text-slate-500">
            <tr>
              <th className="p-3">
                <SortHeader label="User" field="name" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>
                <SortHeader label="Email" field="email" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>Phone</th>
              <th>
                <SortHeader label="Plan" field="plan" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>
                <SortHeader label="Account" field="status" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>
                <SortHeader label="Access" field="access" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>
                <SortHeader label="Joined" field="createdAt" sort={sort} onSort={(next) => { setSort(next); setPage(0); }} />
              </th>
              <th>Checkout / promo</th>
              <th>WhatsApp ref</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {list.isLoading && (
              <tr>
                <td className="p-6 text-slate-500" colSpan={10}>Loading users...</td>
              </tr>
            )}
            {list.isError && (
              <tr>
                <td className="p-6 text-red-600" colSpan={10}>{apiErrorMessage(list.error, "Could not load users")}</td>
              </tr>
            )}
            {!list.isLoading && !list.isError && rows.length === 0 && (
              <tr>
                <td className="p-6 text-slate-500" colSpan={10}>No sellers match this search.</td>
              </tr>
            )}
            {rows.map((row) => {
              const draft = draftFor(row);
              return (
                <tr key={row.id} className="border-t align-top">
                  <td className="p-3">
                    <p className="font-medium">{row.name}</p>
                    <p className="text-xs text-slate-500">{row.displayRole}</p>
                  </td>
                  <td className="p-3">{row.email}</td>
                  <td className="p-3">{row.mobile || "—"}</td>
                  <td className="p-3">
                    <select
                      value={draft.plan}
                      onChange={(event) =>
                        setDrafts((current) => ({ ...current, [row.id]: { ...draft, plan: event.target.value } }))
                      }
                      className="rounded-lg border px-2 py-1.5"
                    >
                      {paidPlans.map((plan) => (
                        <option key={plan.name} value={plan.name}>
                          {planTitle(plan)} · ₹{Number(plan.price || 0).toLocaleString("en-IN")} / {cycleUnit(plan.billingCycle)}
                        </option>
                      ))}
                    </select>
                    <p className="mt-1 text-xs text-slate-500">{planHint(row)}</p>
                  </td>
                  <td className="p-3">
                    <span className={row.status === "DISABLED" ? "font-medium text-rose-700" : "font-medium text-slate-700"}>
                      {row.status === "DISABLED" ? "DISABLED" : row.status}
                    </span>
                  </td>
                  <td className="p-3">
                    <StatusBadge
                      entitled={row.status !== "DISABLED" && row.accessEntitled}
                      status={row.status === "DISABLED" ? "PROFILE OFF" : row.planStatus}
                    />
                  </td>
                  <td className="p-3 text-xs text-slate-500">
                    {row.createdAt
                      ? new Date(row.createdAt).toLocaleString("en-IN", {
                          day: "2-digit",
                          month: "2-digit",
                          year: "numeric",
                          hour: "2-digit",
                          minute: "2-digit",
                          hour12: true,
                        })
                      : "—"}
                  </td>
                  <td className="p-3">
                    <CheckoutPromoCell row={row} />
                  </td>
                  <td className="p-3">
                    <input
                      value={draft.reference}
                      onChange={(event) =>
                        setDrafts((current) => ({ ...current, [row.id]: { ...draft, reference: event.target.value } }))
                      }
                      placeholder="UTR / UPI ref"
                      className="w-36 rounded-lg border px-2 py-1.5 text-xs"
                    />
                  </td>
                  <td className="p-3">
                    <div className="flex flex-wrap gap-2">
                      {row.status === "DISABLED" ? (
                        <button
                          type="button"
                          disabled={action.isPending}
                          onClick={() => openAction(row, "ENABLE_PROFILE")}
                          className="rounded-lg bg-teal-700 px-3 py-1.5 text-white"
                        >
                          Enable profile
                        </button>
                      ) : (
                        <>
                          <button
                            type="button"
                            disabled={action.isPending}
                            onClick={() => openAction(row, "ACTIVATE")}
                            className="rounded-lg bg-teal-700 px-3 py-1.5 text-white"
                          >
                            Activate
                          </button>
                          <button
                            type="button"
                            disabled={action.isPending || !row.accessEntitled}
                            title={
                              row.accessEntitled
                                ? "Switch the paid plan without collecting another payment"
                                : "Access has ended. Prefer Cashfree auto-activate; use Activate only for manual override."
                            }
                            onClick={() => openAction(row, "CHANGE_PLAN")}
                            className="rounded-lg border px-3 py-1.5 disabled:cursor-not-allowed disabled:opacity-50"
                          >
                            Change plan
                          </button>
                          <button
                            type="button"
                            disabled={action.isPending}
                            title="Lock tools only. Account stays Active and the seller can still sign in."
                            onClick={() => openAction(row, "DEACTIVATE")}
                            className="rounded-lg border border-rose-200 px-3 py-1.5 text-rose-700"
                          >
                            Lock access
                          </button>
                          <button
                            type="button"
                            disabled={action.isPending}
                            title="Turn the profile off. Seller cannot sign in until you enable again."
                            onClick={() => openAction(row, "DISABLE_PROFILE")}
                            className="rounded-lg border border-slate-800 px-3 py-1.5 text-slate-900"
                          >
                            Disable profile
                          </button>
                        </>
                      )}
                    </div>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {pending && dialog && (
        <AdminDialog
          title={dialog.title}
          confirmLabel={dialog.confirmLabel}
          danger={dialog.danger}
          pending={action.isPending}
          error={action.isError ? apiErrorMessage(action.error, "Could not update user") : undefined}
          onConfirm={dialog.infoOnly ? () => setPending(null) : confirmPending}
          onClose={() => {
            action.reset();
            setPending(null);
          }}
          cancelLabel={dialog.infoOnly ? "Close" : "Cancel"}
        >
          {dialog.body.map((line) => (
            <p key={line}>{line}</p>
          ))}
        </AdminDialog>
      )}
    </div>
  );
}

function planHint(row: AdminUserRow) {
  const plan = row.plan || "—";
  if (!row.subscriptionEndDate) return `Current ${plan}`;
  if (row.accessEntitled) return `Current ${plan} · access until ${row.subscriptionEndDate}`;
  return `Current ${plan} · access ended ${row.subscriptionEndDate}`;
}

function CheckoutPromoCell({ row }: { row: AdminUserRow }) {
  if (!row.pendingPlan && !row.pendingTotalAmount && !row.promoApplied) {
    return <span className="text-slate-400">—</span>;
  }
  return (
    <div className="max-w-[200px] space-y-1 text-xs">
      {row.pendingPlan && (
        <p>
          Pending <span className="font-semibold">{row.pendingPlan}</span>
        </p>
      )}
      {row.promoApplied ? (
        <p className="rounded-md bg-amber-50 px-1.5 py-0.5 font-medium text-amber-900">
          Promo {row.pendingPromoCode}
          {Number(row.pendingDiscountAmount) > 0
            ? ` · −₹${Number(row.pendingDiscountAmount).toLocaleString("en-IN")}`
            : ""}
        </p>
      ) : (
        <p className="text-slate-500">No promo</p>
      )}
      {row.pendingTotalAmount != null && (
        <p className="text-slate-600">
          Pay ₹{Number(row.pendingTotalAmount).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
        </p>
      )}
    </div>
  );
}

function dialogCopy(pending: PendingAction | null) {
  if (!pending) return null;
  const { row, action, plan } = pending;
  if (action === "ACTIVATE") {
    return {
      title: "Activate paid plan",
      confirmLabel: `Activate ${plan}`,
      danger: false,
      infoOnly: false,
      body: [
        `Confirm that ${row.email} sent the UPI screenshot on WhatsApp.`,
        row.promoApplied
          ? `Promo applied: ${row.pendingPromoCode}. Discount ₹${Number(row.pendingDiscountAmount || 0).toLocaleString("en-IN")} · payable ₹${Number(row.pendingTotalAmount || 0).toLocaleString("en-IN")}.`
          : "No promo code on this checkout.",
        `Catalog Studio will set the plan to ${plan}, unlock the workspace for one billing period, and add a paid entry to Transactions.`,
      ],
    };
  }
  if (action === "DEACTIVATE") {
    return {
      title: "Lock this workspace",
      confirmLabel: "Lock access",
      danger: true,
      infoOnly: false,
      body: [
        `${row.email} will be asked to recharge. Listings stay in the account. Tools stay locked until you activate a paid plan.`,
        "Account stays Active (seller can still sign in). Access becomes needs recharge. This does not disable the profile.",
      ],
    };
  }
  if (action === "DISABLE_PROFILE") {
    return {
      title: "Disable this profile",
      confirmLabel: "Disable profile",
      danger: true,
      infoOnly: false,
      body: [
        `${row.email} will not be able to sign in until you click Enable profile.`,
        "Listings stay stored. This is stronger than Lock access.",
      ],
    };
  }
  if (action === "ENABLE_PROFILE") {
    return {
      title: "Enable this profile",
      confirmLabel: "Enable profile",
      danger: false,
      infoOnly: false,
      body: [
        `${row.email} will be able to sign in again.`,
        "If tools were locked earlier, use Activate after enabling if they still need a paid plan.",
      ],
    };
  }
  if (!row.accessEntitled) {
    return {
      title: "Access has ended",
      confirmLabel: `Activate ${plan}`,
      danger: false,
      infoOnly: false,
      body: [
        `${row.email} is on ${row.plan || "no plan"}, and access ${row.subscriptionEndDate ? `ended on ${row.subscriptionEndDate}` : "is not active"}.`,
        "Changing the plan does not reopen the workspace. After Cashfree payment (or manual confirmation), activate the selected plan.",
      ],
    };
  }
  if ((row.plan || "").toUpperCase() === plan.toUpperCase()) {
    return {
      title: "Plan already active",
      confirmLabel: "OK",
      danger: false,
      infoOnly: true,
      body: [
        `${row.email} is already on ${plan}${row.subscriptionEndDate ? ` until ${row.subscriptionEndDate}` : ""}. Select a different plan to switch.`,
      ],
    };
  }
  return {
    title: "Switch plan",
    confirmLabel: `Switch to ${plan}`,
    danger: false,
    infoOnly: false,
    body: [
      `Switch ${row.email} from ${row.plan} to ${plan}.`,
      `Access continues until ${row.subscriptionEndDate || "the current period ends"}. This does not collect a new payment. A plan-change record is added to Transactions.`,
    ],
  };
}
