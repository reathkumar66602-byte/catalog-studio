import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { BookOpen, History, Plus, RefreshCw } from "lucide-react";
import { api } from "../../api/client";
import { StoreWorkspaceNotice, storeHttpStatus } from "./StoreWorkspaceNotice";
import { VaultUnlockBanner, vaultLockedError } from "../settings/VaultUnlockBanner";
import type { WholesaleStore } from "./wholesale";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

type PartyRow = {
  id: string;
  name: string;
  phone?: string | null;
  email?: string | null;
  gstin?: string | null;
  address?: string | null;
  openingBalance: number;
  currentBalance: number;
  createdAt: string;
};

type EntryRow = {
  id: string;
  entryType: "OPENING" | "DEBIT_BILL" | "CREDIT_PAYMENT" | "CREDIT_NOTE";
  amount: number;
  balanceAfter: number;
  paymentMode?: string | null;
  referenceId?: string | null;
  note?: string | null;
  createdAt: string;
};

type StockMovementRow = {
  id: string;
  productId: number;
  variantId: number;
  movementType: string;
  qtyDelta: number;
  onHandAfter: number;
  reservedAfter: number;
  referenceType?: string | null;
  referenceId?: string | null;
  note?: string | null;
  createdAt: string;
};

function formatInr(n: number) {
  return `₹${Number(n || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

/** Plain-language labels for stock movement codes. */
function stockMovementLabel(type: string) {
  switch (type) {
    case "ONLINE_RESERVE":
      return "Buyer reserved (online)";
    case "ONLINE_RELEASE":
      return "Reservation cancelled";
    case "ONLINE_SALE":
      return "Sold (online order)";
    case "OFFLINE_BILL":
      return "Sold (shop bill)";
    case "RESTOCK_CANCEL":
      return "Stock returned";
    case "MANUAL_ADJUST":
      return "You changed stock";
    case "OPENING":
      return "Opening stock";
    case "INWARD_GRN":
      return "Stock received in";
    default:
      return type.replaceAll("_", " ");
  }
}

export function SupplierKhataLedgerPage() {
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();
  const [tab, setTab] = useState<"khata" | "stock">("khata");
  const [selectedPartyId, setSelectedPartyId] = useState<string>("");
  const [showAddParty, setShowAddParty] = useState(false);

  // Add party form
  const [pName, setPName] = useState("");
  const [pPhone, setPPhone] = useState("");
  const [pGstin, setPGstin] = useState("");
  const [pAddress, setPAddress] = useState("");
  const [pOpening, setPOpening] = useState("0");

  // Record entry form
  const [entryType, setEntryType] = useState<"DEBIT_BILL" | "CREDIT_PAYMENT" | "CREDIT_NOTE">("CREDIT_PAYMENT");
  const [amount, setAmount] = useState("");
  const [paymentMode, setPaymentMode] = useState("UPI");
  const [referenceId, setReferenceId] = useState("");
  const [note, setNote] = useState("");
  const [stockPage, setStockPage] = useState(0);

  const store = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () => ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    retry: false,
  });
  const parties = useQuery({
    queryKey: ["ws-supplier-parties"],
    queryFn: async () => (await api.get("/wholesale/supplier/parties")).data.data as PartyRow[],
    retry: false,
  });

  const activePartyId = selectedPartyId || parties.data?.[0]?.id || "";
  const activeParty = parties.data?.find((p) => p.id === activePartyId);

  const entries = useQuery({
    queryKey: ["ws-party-entries", activePartyId],
    enabled: Boolean(activePartyId) && tab === "khata",
    queryFn: async () =>
      (await api.get(`/wholesale/supplier/parties/${activePartyId}/entries`, { params: { page: 0, size: 50 } })).data
        .data as { items: EntryRow[] },
  });

  const stockLedger = useQuery({
    queryKey: ["ws-stock-ledger", stockPage],
    enabled: tab === "stock",
    queryFn: async () =>
      (await api.get("/wholesale/supplier/stock-ledger", { params: { page: stockPage, size: 30 } })).data.data as {
        items: StockMovementRow[];
        hasNext?: boolean;
      },
  });

  const createParty = useMutation({
    mutationFn: async () =>
      (
        await api.post("/wholesale/supplier/parties", {
          name: pName.trim(),
          phone: pPhone.trim() || null,
          gstin: pGstin.trim() || null,
          address: pAddress.trim() || null,
          openingBalance: Number(pOpening || 0),
        })
      ).data.data as PartyRow,
    onSuccess: (created) => {
      qc.invalidateQueries({ queryKey: ["ws-supplier-parties"] });
      setSelectedPartyId(created.id);
      setShowAddParty(false);
      setPName("");
      setPPhone("");
      setPGstin("");
      setPAddress("");
      setPOpening("0");
    },
  });

  const recordEntry = useMutation({
    mutationFn: async () =>
      (
        await api.post(`/wholesale/supplier/parties/${activePartyId}/entries`, {
          entryType,
          amount: Number(amount),
          paymentMode,
          referenceId: referenceId.trim() || null,
          note: note.trim() || null,
        })
      ).data.data as EntryRow,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["ws-supplier-parties"] });
      qc.invalidateQueries({ queryKey: ["ws-party-entries", activePartyId] });
      setAmount("");
      setReferenceId("");
      setNote("");
    },
  });

  const totalReceivable = (parties.data || []).reduce((acc, p) => acc + Number(p.currentBalance || 0), 0);
  const khataHttp = storeHttpStatus(parties.error) ?? storeHttpStatus(store.error);
  if (khataHttp === 402 || khataHttp === 403) {
    return <StoreWorkspaceNotice error={parties.error || store.error} store={store.data} action="khata" />;
  }

  return (
    <div className="mx-auto max-w-6xl space-y-5">
      {planReadOnly && <PlanReadOnlyBanner />}
      {tab === "khata" && <VaultUnlockBanner force={vaultLockedError(parties.error) || vaultLockedError(entries.error)} />}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">Party Khata &amp; Stock Book</h1>
          <p className="text-sm text-slate-500">
            Party Khata = who owes you money (udhaar). Stock Book = every time stock goes in or out.
          </p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setTab("khata")}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === "khata"
                ? "bg-teal-700 text-white"
                : "border text-slate-700 hover:bg-slate-50 dark:text-slate-200 dark:hover:bg-slate-800"
            }`}
          >
            <BookOpen className="h-4 w-4" />
            Party Khata
          </button>
          <button
            type="button"
            onClick={() => setTab("stock")}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === "stock"
                ? "bg-teal-700 text-white"
                : "border text-slate-700 hover:bg-slate-50 dark:text-slate-200 dark:hover:bg-slate-800"
            }`}
          >
            <History className="h-4 w-4" />
            Stock Book
          </button>
        </div>
      </div>

      {tab === "khata" && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <div>
              <p className="text-xs uppercase tracking-wide text-slate-500">Total Receivable (Udhaar)</p>
              <p className="text-2xl font-bold text-teal-700 dark:text-teal-300">{formatInr(totalReceivable)}</p>
            </div>
            {!planReadOnly && (
            <button
              type="button"
              onClick={() => setShowAddParty((v) => !v)}
              className="inline-flex items-center gap-2 rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800"
            >
              <Plus className="h-4 w-4" />
              Add Party
            </button>
            )}
          </div>

          {showAddParty && !planReadOnly && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (pName.trim()) createParty.mutate();
              }}
              className="grid gap-3 rounded-2xl border bg-white p-4 sm:grid-cols-2 lg:grid-cols-3 dark:border-slate-800 dark:bg-slate-900"
            >
              <input
                required
                placeholder="Party / Shop Name *"
                value={pName}
                onChange={(e) => setPName(e.target.value)}
                className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                placeholder="Phone"
                value={pPhone}
                onChange={(e) => setPPhone(e.target.value)}
                className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                placeholder="GSTIN (optional)"
                value={pGstin}
                onChange={(e) => setPGstin(e.target.value)}
                className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                placeholder="Address"
                value={pAddress}
                onChange={(e) => setPAddress(e.target.value)}
                className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                type="number"
                min="0"
                step="0.01"
                placeholder="Opening Balance (₹)"
                value={pOpening}
                onChange={(e) => setPOpening(e.target.value)}
                className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              <button
                type="submit"
                disabled={createParty.isPending}
                className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-60"
              >
                {createParty.isPending ? "Saving..." : "Save Party"}
              </button>
            </form>
          )}

          <div className="grid gap-4 lg:grid-cols-3">
            <div className="rounded-2xl border bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
              <p className="mb-2 px-2 text-xs font-semibold uppercase tracking-wide text-slate-500">
                Parties ({parties.data?.length || 0})
              </p>
              <div className="space-y-1">
                {(parties.data || []).map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => setSelectedPartyId(p.id)}
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-left text-sm ${
                      p.id === activePartyId
                        ? "bg-teal-50 font-semibold text-teal-900 dark:bg-teal-950/60 dark:text-teal-200"
                        : "hover:bg-slate-50 dark:hover:bg-slate-800"
                    }`}
                  >
                    <div>
                      <div>{p.name}</div>
                      {p.phone && <div className="text-xs text-slate-500">{p.phone}</div>}
                    </div>
                    <span className="font-semibold">{formatInr(p.currentBalance)}</span>
                  </button>
                ))}
                {!parties.isLoading && (parties.data?.length || 0) === 0 && (
                  <p className="p-3 text-sm text-slate-500">
                    {planReadOnly ? "No parties in this khata." : "No parties yet. Click “Add Party” to start."}
                  </p>
                )}
              </div>
            </div>

            <div className="space-y-4 lg:col-span-2">
              {activeParty ? (
                <>
                  {planReadOnly ? (
                    <div className="rounded-2xl border bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
                      <div className="flex items-center justify-between">
                        <div>
                          <h2 className="font-semibold">{activeParty.name}</h2>
                          <p className="text-xs text-slate-500">
                            {activeParty.gstin ? `GSTIN: ${activeParty.gstin}` : "Unregistered / Walk-in"}
                          </p>
                        </div>
                        <div className="text-right">
                          <p className="text-xs text-slate-500">Current Due</p>
                          <p className="text-lg font-bold text-teal-700 dark:text-teal-300">
                            {formatInr(activeParty.currentBalance)}
                          </p>
                        </div>
                      </div>
                    </div>
                  ) : (
                  <form
                    onSubmit={(e) => {
                      e.preventDefault();
                      if (Number(amount) > 0) recordEntry.mutate();
                    }}
                    className="grid gap-3 rounded-2xl border bg-white p-4 sm:grid-cols-2 dark:border-slate-800 dark:bg-slate-900"
                  >
                    <div className="sm:col-span-2 flex items-center justify-between">
                      <div>
                        <h2 className="font-semibold">{activeParty.name}</h2>
                        <p className="text-xs text-slate-500">
                          {activeParty.gstin ? `GSTIN: ${activeParty.gstin}` : "Unregistered / Walk-in"}
                        </p>
                      </div>
                      <div className="text-right">
                        <p className="text-xs text-slate-500">Current Due</p>
                        <p className="text-lg font-bold text-teal-700 dark:text-teal-300">
                          {formatInr(activeParty.currentBalance)}
                        </p>
                      </div>
                    </div>
                    <select
                      value={entryType}
                      onChange={(e) => setEntryType(e.target.value as typeof entryType)}
                      className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                    >
                      <option value="CREDIT_PAYMENT">Payment Received (-)</option>
                      <option value="DEBIT_BILL">Credit Bill / Udhaar (+)</option>
                      <option value="CREDIT_NOTE">Credit Note / Return (-)</option>
                    </select>
                    <input
                      required
                      type="number"
                      min="0.01"
                      step="0.01"
                      placeholder="Amount (₹) *"
                      value={amount}
                      onChange={(e) => setAmount(e.target.value)}
                      className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                    />
                    <select
                      value={paymentMode}
                      onChange={(e) => setPaymentMode(e.target.value)}
                      className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                    >
                      <option value="UPI">UPI</option>
                      <option value="CASH">Cash</option>
                      <option value="BANK">Bank Transfer</option>
                      <option value="CHEQUE">Cheque</option>
                      <option value="CREDIT">Credit</option>
                    </select>
                    <input
                      placeholder="Invoice / UTR Ref (optional)"
                      value={referenceId}
                      onChange={(e) => setReferenceId(e.target.value)}
                      className="rounded-xl border px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                    />
                    <input
                      placeholder="Note (optional)"
                      value={note}
                      onChange={(e) => setNote(e.target.value)}
                      className="rounded-xl border px-3 py-2 text-sm sm:col-span-2 dark:border-slate-700 dark:bg-slate-950"
                    />
                    <button
                      type="submit"
                      disabled={recordEntry.isPending}
                      className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800 sm:col-span-2 disabled:opacity-60"
                    >
                      {recordEntry.isPending ? "Recording..." : "Record Entry"}
                    </button>
                  </form>
                  )}

                  <div className="overflow-x-auto rounded-2xl border bg-white dark:border-slate-800 dark:bg-slate-900">
                    <table className="w-full text-left text-sm">
                      <thead className="border-b bg-slate-50 text-xs uppercase text-slate-500 dark:border-slate-800 dark:bg-slate-950">
                        <tr>
                          <th className="px-4 py-3">Date</th>
                          <th className="px-4 py-3">Type</th>
                          <th className="px-4 py-3">Mode / Ref</th>
                          <th className="px-4 py-3 text-right">Amount</th>
                          <th className="px-4 py-3 text-right">Balance</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y dark:divide-slate-800">
                        {(entries.data?.items || []).map((e) => (
                          <tr key={e.id}>
                            <td className="px-4 py-2.5 text-xs text-slate-500">
                              {new Date(e.createdAt).toLocaleString("en-IN")}
                            </td>
                            <td className="px-4 py-2.5 font-medium">{e.entryType}</td>
                            <td className="px-4 py-2.5 text-xs text-slate-500">
                              {[e.paymentMode, e.referenceId, e.note].filter(Boolean).join(" • ") || "—"}
                            </td>
                            <td className="px-4 py-2.5 text-right font-semibold">{formatInr(e.amount)}</td>
                            <td className="px-4 py-2.5 text-right">{formatInr(e.balanceAfter)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </>
              ) : (
                <div className="rounded-2xl border bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
                  Select or add a party to view their Khata ledger.
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {tab === "stock" && (
        <div className="space-y-3">
          <div className="rounded-2xl border bg-slate-50 p-4 text-sm text-slate-600 dark:border-slate-800 dark:bg-slate-950 dark:text-slate-300">
            <p className="font-semibold text-slate-800 dark:text-slate-100">What is Stock Book?</p>
            <p className="mt-1">
              A diary of stock changes: shop bill sold, online order reserved/sold, cancel returned stock, or you
              edited stock by hand. <strong>+</strong> means stock went up; <strong>−</strong> means stock went down.
            </p>
          </div>
          <div className="flex justify-end">
            <button
              type="button"
              onClick={() => stockLedger.refetch()}
              className="inline-flex items-center gap-2 rounded-xl border px-3 py-1.5 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-slate-800"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Refresh
            </button>
          </div>
          <div className="overflow-x-auto rounded-2xl border bg-white dark:border-slate-800 dark:bg-slate-900">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-500 dark:border-slate-800 dark:bg-slate-950">
                <tr>
                  <th className="px-4 py-3">Date</th>
                  <th className="px-4 py-3">What happened</th>
                  <th className="px-4 py-3 text-right">Qty change</th>
                  <th className="px-4 py-3 text-right">Stock left</th>
                  <th className="px-4 py-3 text-right">Reserved</th>
                  <th className="px-4 py-3">Bill / note</th>
                </tr>
              </thead>
              <tbody className="divide-y dark:divide-slate-800">
                {(stockLedger.data?.items || []).map((m) => (
                  <tr key={m.id}>
                    <td className="px-4 py-2.5 text-xs text-slate-500">
                      {new Date(m.createdAt).toLocaleString("en-IN")}
                    </td>
                    <td className="px-4 py-2.5 font-medium">{stockMovementLabel(m.movementType)}</td>
                    <td
                      className={`px-4 py-2.5 text-right font-semibold ${
                        m.qtyDelta >= 0 ? "text-emerald-600" : "text-rose-600"
                      }`}
                    >
                      {m.qtyDelta >= 0 ? `+${m.qtyDelta}` : m.qtyDelta}
                    </td>
                    <td className="px-4 py-2.5 text-right">{m.onHandAfter}</td>
                    <td className="px-4 py-2.5 text-right">{m.reservedAfter}</td>
                    <td className="px-4 py-2.5 text-xs text-slate-500">
                      {[m.referenceId, m.note].filter(Boolean).join(" • ") || "—"}
                    </td>
                  </tr>
                ))}
                {!stockLedger.isLoading && (stockLedger.data?.items?.length || 0) === 0 && (
                  <tr>
                    <td colSpan={6} className="px-4 py-8 text-center text-sm text-slate-500">
                      No stock changes yet. Create a shop bill, accept an online order, or edit stock — it will show here.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              disabled={stockPage === 0}
              onClick={() => setStockPage((p) => Math.max(0, p - 1))}
              className="rounded-lg border px-3 py-1.5 text-xs font-semibold disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={!stockLedger.data?.hasNext}
              onClick={() => setStockPage((p) => p + 1)}
              className="rounded-lg border px-3 py-1.5 text-xs font-semibold disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
