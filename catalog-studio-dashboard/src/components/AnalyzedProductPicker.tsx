import { useEffect, useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Check, Search, Sparkles, X } from "lucide-react";
import { api } from "../api/client";
import type { Product } from "../types";

type PagePayload = {
  content?: Product[];
  totalElements?: number;
  totalPages?: number;
  last?: boolean;
};

function normalizeTitle(value: string | null | undefined): string {
  return (value || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

type Props = {
  selectedId: string;
  onSelect: (product: Product) => void;
  disabled?: boolean;
  loadingLabel?: string;
  /** Product IDs already present in target inventory (e.g. OMS variants). */
  alreadyAddedIds?: Iterable<string>;
  /** Normalized or raw titles already present in target inventory (e.g. Supplier store). */
  alreadyAddedTitles?: Iterable<string>;
  title?: string;
  subtitle?: string;
};

/**
 * Scalable, searchable picker for already-analyzed products.
 * - Uses server-side `?q=` search + pagination so 100–10,000+ analyzed products stay fast.
 * - Hides products already added to inventory by default (with 1-click toggle to show them).
 */
export function AnalyzedProductPicker({
  selectedId,
  onSelect,
  disabled,
  loadingLabel,
  alreadyAddedIds,
  alreadyAddedTitles,
  title = "Reuse an already-analyzed product (no re-analysis needed)",
  subtitle = "Search by name, colour, or category. Products already in your inventory are hidden automatically.",
}: Props) {
  const [search, setSearch] = useState("");
  const [debouncedQ, setDebouncedQ] = useState("");
  const [pageSize, setPageSize] = useState(24);
  const [hideAlreadyAdded, setHideAlreadyAdded] = useState(true);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQ(search.trim());
      setPageSize(24);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [search]);

  const query = useQuery({
    queryKey: ["analyzed-products-picker", debouncedQ, pageSize],
    queryFn: async () => {
      const { data } = await api.get("/products", {
        params: {
          q: debouncedQ || undefined,
          page: 0,
          size: pageSize,
        },
      });
      return (data.data || {}) as PagePayload;
    },
    staleTime: 20_000,
    placeholderData: (prev) => prev,
  });

  const addedIdSet = useMemo(() => new Set(alreadyAddedIds || []), [alreadyAddedIds]);
  const addedTitleSet = useMemo(() => {
    const out = new Set<string>();
    for (const raw of alreadyAddedTitles || []) {
      const norm = normalizeTitle(raw);
      if (norm) out.add(norm);
    }
    return out;
  }, [alreadyAddedTitles]);

  const allItems = query.data?.content || [];
  const totalElements = query.data?.totalElements ?? allItems.length;
  const hasMore = query.data ? !query.data.last && allItems.length < totalElements : false;

  const { visibleItems, hiddenCount } = useMemo(() => {
    let hidden = 0;
    const list: { product: Product; alreadyAdded: boolean }[] = [];
    for (const item of allItems) {
      const normName = normalizeTitle(item.name || item.productType);
      const isAdded =
        addedIdSet.has(item.id) || (normName.length > 0 && addedTitleSet.has(normName));
      if (isAdded && hideAlreadyAdded && item.id !== selectedId) {
        hidden += 1;
        continue;
      }
      list.push({ product: item, alreadyAdded: isAdded });
    }
    return { visibleItems: list, hiddenCount: hidden };
  }, [allItems, addedIdSet, addedTitleSet, hideAlreadyAdded, selectedId]);

  if (!query.isLoading && !debouncedQ && allItems.length === 0) {
    return null;
  }

  return (
    <div className="space-y-2.5 rounded-2xl border border-teal-200 bg-teal-50/60 p-3.5 text-sm dark:border-teal-900 dark:bg-teal-950/30">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <p className="flex items-center gap-1.5 font-semibold text-teal-950 dark:text-teal-100">
            <Sparkles size={15} className="shrink-0 text-teal-700" />
            {title}
          </p>
          <p className="mt-0.5 text-xs text-slate-600 dark:text-slate-300">{subtitle}</p>
        </div>
        {loadingLabel && <span className="text-xs font-medium text-teal-800">{loadingLabel}</span>}
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <div className="relative min-w-[200px] flex-1">
          <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={search}
            disabled={disabled}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search analyzed products by name, colour, category…"
            className="w-full rounded-xl border border-slate-200 bg-white py-2 pl-8 pr-8 text-sm outline-none focus:border-teal-600 focus:ring-2 focus:ring-teal-100 dark:border-slate-700 dark:bg-slate-900"
          />
          {search && (
            <button
              type="button"
              aria-label="Clear search"
              onClick={() => setSearch("")}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-full p-0.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            >
              <X size={13} />
            </button>
          )}
        </div>
        <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200">
          <input
            type="checkbox"
            checked={hideAlreadyAdded}
            onChange={(e) => setHideAlreadyAdded(e.target.checked)}
            className="h-3.5 w-3.5 accent-teal-700"
          />
          Hide already added
          {hiddenCount > 0 && (
            <span className="rounded-full bg-teal-100 px-1.5 py-0.5 text-[10px] font-semibold text-teal-800">
              {hiddenCount}
            </span>
          )}
        </label>
      </div>

      <div className="max-h-60 space-y-1.5 overflow-y-auto pr-0.5">
        {query.isLoading && allItems.length === 0 ? (
          <p className="py-3 text-center text-xs text-slate-500">Loading analyzed products…</p>
        ) : visibleItems.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white/80 px-3 py-4 text-center text-xs text-slate-500 dark:border-slate-700 dark:bg-slate-900/60">
            {hiddenCount > 0 ? (
              <span>
                All {hiddenCount} matching analyzed product{hiddenCount === 1 ? "" : "s"} are already in your inventory.{" "}
                <button
                  type="button"
                  onClick={() => setHideAlreadyAdded(false)}
                  className="font-semibold text-teal-700 underline"
                >
                  Show them
                </button>
              </span>
            ) : (
              <span>No analyzed products match "{debouncedQ}".</span>
            )}
          </div>
        ) : (
          visibleItems.map(({ product, alreadyAdded }) => {
            const thumb = product.images?.[0]?.url;
            const isSelected = product.id === selectedId;
            const displayName = product.name || product.productType || "Untitled product";
            const meta = [product.primaryColor, product.productType, product.category]
              .filter(Boolean)
              .slice(0, 3)
              .join(" · ");
            return (
              <button
                key={product.id}
                type="button"
                disabled={disabled}
                onClick={() => onSelect(product)}
                className={`flex w-full items-center gap-3 rounded-xl border p-2 text-left transition ${
                  isSelected
                    ? "border-teal-600 bg-white ring-2 ring-teal-100 dark:bg-slate-900"
                    : "border-slate-200/80 bg-white/90 hover:border-teal-400 hover:bg-white dark:border-slate-700 dark:bg-slate-900/80"
                } disabled:opacity-60`}
              >
                <div className="h-11 w-10 shrink-0 overflow-hidden rounded-lg bg-slate-100 dark:bg-slate-800">
                  {thumb ? (
                    <img src={thumb} alt="" className="h-full w-full object-cover" />
                  ) : (
                    <div className="flex h-full w-full items-center justify-center text-[10px] text-slate-400">
                      No img
                    </div>
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">{displayName}</p>
                  <p className="truncate text-xs text-slate-500">
                    {meta || "Analyzed product"}
                    {product.createdAt ? ` · ${new Date(product.createdAt).toLocaleDateString("en-IN")}` : ""}
                  </p>
                </div>
                <div className="flex shrink-0 items-center gap-1.5">
                  {alreadyAdded && (
                    <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-600 dark:bg-slate-800 dark:text-slate-300">
                      In inventory
                    </span>
                  )}
                  {isSelected && (
                    <span className="inline-flex h-5 w-5 items-center justify-center rounded-full bg-teal-700 text-white">
                      <Check size={12} />
                    </span>
                  )}
                </div>
              </button>
            );
          })
        )}
      </div>

      {hasMore && (
        <div className="flex items-center justify-between pt-1 text-xs text-slate-500">
          <span>
            Showing {allItems.length} of {totalElements} analyzed products
          </span>
          <button
            type="button"
            disabled={query.isFetching}
            onClick={() => setPageSize((s) => s + 36)}
            className="font-semibold text-teal-700 hover:underline disabled:opacity-50"
          >
            {query.isFetching ? "Loading…" : "Load more"}
          </button>
        </div>
      )}
    </div>
  );
}
