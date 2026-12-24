import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useMemo, useState } from "react";
import { Package } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

type VariantRow = {
  id: string;
  productId: string;
  productName?: string | null;
  sku: string;
  sizeLabel?: string | null;
  colorLabel?: string | null;
  onHand: number;
  reserved: number;
  available: number;
  price?: number | string | null;
  status?: string;
};

export function InventoryPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();
  const [q, setQ] = useState("");
  const [editId, setEditId] = useState<string | null>(null);
  const [onHand, setOnHand] = useState("0");
  const [note, setNote] = useState("");

  const inventory = useQuery({
    queryKey: ["inventory"],
    queryFn: async () => (await api.get("/inventory")).data.data as VariantRow[],
  });

  const rows = useMemo(() => {
    const list = inventory.data || [];
    const needle = q.trim().toLowerCase();
    if (!needle) return list;
    return list.filter((row) =>
      [row.sku, row.productName, row.sizeLabel, row.colorLabel]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(needle)),
    );
  }, [inventory.data, q]);

  const lowStockCount = useMemo(
    () => (inventory.data || []).filter((row) => Number(row.available) <= 10).length,
    [inventory.data],
  );

  const adjust = useMutation({
    mutationFn: () =>
      api.post("/inventory/adjust", {
        variantId: editId,
        onHand: Number(onHand),
        note: note || undefined,
      }),
    onSuccess: async () => {
      setEditId(null);
      setNote("");
      await qc.invalidateQueries({ queryKey: ["inventory"] });
    },
  });

  return (
    <div className="space-y-6">
      {planReadOnly && <PlanReadOnlyBanner />}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">{t("nav.inventory")}</h1>
          <p className="text-slate-500">
            Catalog Studio owned stock. After AI analysis, add variants here, then list on Meesho, Amazon, or Flipkart.
          </p>
        </div>
        {!planReadOnly && (
        <Link to="/products/analyze" className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white">
          Analyze product
        </Link>
        )}
      </div>

      {lowStockCount > 0 && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
          <strong>{lowStockCount}</strong> SKUs at or below 10 available. Restock before channel stock sync fails.{" "}
          <Link to="/analytics/sales" className="font-semibold text-teal-800">
            View sales analytics
          </Link>
        </div>
      )}

      <div className="flex flex-wrap gap-3">
        <input
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder="Search SKU, product, size, color"
          className="min-w-[240px] flex-1 rounded-xl border border-slate-200 px-3 py-2 text-sm dark:border-slate-700"
        />
        <div className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-600 dark:border-slate-800 dark:bg-slate-900">
          <Package size={14} className="mr-1 inline" />
          {rows.length} SKUs
        </div>
      </div>

      {inventory.isLoading && <p className="text-sm text-slate-500">Loading inventory…</p>}
      {inventory.isError && (
        <p className="text-sm text-red-600">{apiErrorMessage(inventory.error, "Could not load inventory")}</p>
      )}
      {!inventory.isLoading && rows.length === 0 && (
        <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center text-slate-500">
          No stock yet. Analyze a product, save it, then add SKU variants from the review page.
        </div>
      )}

      <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-50 text-slate-500 dark:bg-slate-800/60">
            <tr>
              <th className="p-3">Product</th>
              <th>SKU</th>
              <th>Size / color</th>
              <th>On hand</th>
              <th>Reserved</th>
              <th>Available</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id} className="border-t border-slate-100 dark:border-slate-800">
                <td className="p-3 font-medium">{row.productName || "—"}</td>
                <td>{row.sku}</td>
                <td>{[row.sizeLabel, row.colorLabel].filter(Boolean).join(" / ") || "—"}</td>
                <td>{row.onHand}</td>
                <td>{row.reserved}</td>
                <td>{row.available}</td>
                <td className="p-3">
                  <div className="flex flex-wrap gap-2">
                    {!planReadOnly && (
                    <button
                      type="button"
                      className="text-teal-700"
                      onClick={() => {
                        setEditId(row.id);
                        setOnHand(String(row.onHand));
                      }}
                    >
                      Adjust
                    </button>
                    )}
                    <Link to={`/products/${row.productId}/review`} className="text-slate-600">
                      Open product
                    </Link>
                    {!planReadOnly && (
                    <Link
                      to={`/orders?listVariant=${row.id}`}
                      className="text-slate-600"
                    >
                      List on channel
                    </Link>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {editId && !planReadOnly && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/40 p-4">
          <div className="w-full max-w-md space-y-4 rounded-2xl bg-white p-5 dark:bg-slate-900">
            <h2 className="text-lg font-semibold">Adjust stock</h2>
            <label className="block text-sm">
              On hand
              <input
                type="number"
                min={0}
                value={onHand}
                onChange={(e) => setOnHand(e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
              />
            </label>
            <label className="block text-sm">
              Note
              <input
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Optional"
                className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
              />
            </label>
            {adjust.isError && <p className="text-sm text-red-600">{apiErrorMessage(adjust.error)}</p>}
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setEditId(null)} className="rounded-xl border px-4 py-2 text-sm">
                Cancel
              </button>
              <button
                type="button"
                disabled={adjust.isPending}
                onClick={() => adjust.mutate()}
                className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
              >
                {adjust.isPending ? "Saving…" : "Save"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
