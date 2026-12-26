import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { AlertTriangle, CheckCircle2, ChevronDown, Layers, Rocket, Store } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import type { SubscriptionStatus } from "../../types";
import { ProductVariantsPanel } from "../inventory/ProductVariantsPanel";
import { canSupply, type ProductDetail, type WholesaleCategory } from "../wholesale/wholesale";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

const LIVE_CHANNELS = [
  { id: "MEESHO", label: "Meesho", hint: "Sync via Meesho Supplier Panel" },
  { id: "FLIPKART", label: "Flipkart", hint: "Sync via Flipkart Seller API" },
  { id: "AMAZON", label: "Amazon", hint: "Sync via Amazon SP-API" },
] as const;

type LiveChannelId = (typeof LIVE_CHANNELS)[number]["id"];

type VariantRow = {
  id: string;
  sku: string;
  sizeLabel?: string | null;
  colorLabel?: string | null;
  onHand: number;
  available: number;
  price?: number | string | null;
};

type PublishOutcome = {
  summary: string;
  wholesaleTitle?: string;
  sku: string;
  channelResults: { channel: string; ok: boolean; message: string }[];
};

function suggestSku(productName: string | undefined, sizeLabel: string) {
  return `CS-${(productName || "ITEM")
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, "-")
    .replace(/^-|-$/g, "")
    .slice(0, 24)}-${(sizeLabel || "OS").toUpperCase()}`;
}

function suggestWholesaleCode(title: string) {
  const words = title
    .toUpperCase()
    .replace(/[^A-Z0-9\s]/g, " ")
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 3);
  const prefix = (words.map((w) => w.slice(0, 3)).join("-") || "SKU").slice(0, 24);
  const suffix = String(Date.now() % 10000).padStart(4, "0");
  return `${prefix}-${suffix}`.slice(0, 60);
}

/**
 * Step 2 of the Review page:
 * One clean, multi-checkbox publishing hub — choose where to save stock
 * (Central Inventory + optional Wholesale Store) and which marketplaces to list on
 * (Meesho, Flipkart, Amazon), set SKU/Size/Color/Stock/Price, and publish in one click.
 */
export function ProductGoLivePanel({
  productId,
  productName,
  primaryColor,
  description,
  productType,
  category,
  gender,
  onBeforePublish,
}: {
  productId: string;
  productName?: string;
  primaryColor?: string;
  description?: string;
  productType?: string;
  category?: string;
  gender?: string;
  onBeforePublish?: () => Promise<void>;
}) {
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();

  // Destination checkboxes (Central Inventory is always included as master source of truth)
  const [saveToWholesale, setSaveToWholesale] = useState(false);
  const [publishWholesale, setPublishWholesale] = useState(true);
  const [categoryId, setCategoryId] = useState("");

  // Multi-select marketplace checkboxes
  const [selectedChannels, setSelectedChannels] = useState<LiveChannelId[]>([]);

  // Variant & stock fields
  const [variantId, setVariantId] = useState("");
  const [sku, setSku] = useState("");
  const [sizeLabel, setSizeLabel] = useState("M");
  const [colorLabel, setColorLabel] = useState(primaryColor || "");
  const [initialOnHand, setInitialOnHand] = useState("25");
  const [price, setPrice] = useState("");
  const [outcome, setOutcome] = useState<PublishOutcome | null>(null);

  useEffect(() => {
    if (primaryColor) setColorLabel((current) => current || primaryColor);
  }, [primaryColor]);

  const sub = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
  });
  const isSupplier = canSupply(sub.data);

  useEffect(() => {
    if (isSupplier) setSaveToWholesale(true);
  }, [isSupplier]);

  const store = useQuery({
    queryKey: ["ws-my-store"],
    queryFn: async () => (await api.get("/wholesale/supplier/store")).data.data,
    enabled: isSupplier,
    retry: false,
  });

  const categories = useQuery({
    queryKey: ["ws-categories"],
    queryFn: async () => (await api.get("/wholesale/categories")).data.data as WholesaleCategory[],
    enabled: isSupplier,
    staleTime: 60_000,
  });

  useEffect(() => {
    if (!isSupplier || categoryId || !categories.data?.length) return;
    const needle = `${gender || ""} ${category || ""} ${productType || ""} ${productName || ""}`.toLowerCase();
    const match =
      categories.data.find((c) => /kid|girl|boy|baby|child/i.test(needle) && /kid/i.test(`${c.name} ${c.slug}`)) ||
      categories.data.find((c) => /women|ladies|saree|kurti|lehenga/i.test(needle) && /ladies|women/i.test(`${c.name} ${c.slug}`)) ||
      categories.data.find((c) => /\bmen\b|mens/i.test(needle) && /men/i.test(`${c.name} ${c.slug}`)) ||
      categories.data.find((c) => needle && (needle.includes(c.name.toLowerCase()) || needle.includes(c.slug.replace(/-/g, " ")))) ||
      categories.data[0];
    if (match) setCategoryId(match.id);
  }, [isSupplier, categories.data, gender, category, productType, productName, categoryId]);

  const variants = useQuery({
    queryKey: ["product-variants", productId],
    queryFn: async () => (await api.get(`/products/${productId}/variants`)).data.data as VariantRow[],
    enabled: Boolean(productId),
  });

  const unitPrice = useMemo(() => {
    const n = Number(price);
    return Number.isFinite(n) && n >= 0 && price.trim() !== "" ? n : 499;
  }, [price]);

  function toggleChannel(id: LiveChannelId) {
    setSelectedChannels((curr) =>
      curr.includes(id) ? curr.filter((c) => c !== id) : [...curr, id],
    );
  }

  async function ensureSellerVariant(): Promise<VariantRow> {
    if (variantId) {
      const found = variants.data?.find((v) => v.id === variantId);
      if (found) return found;
    }
    const generated = sku.trim() || suggestSku(productName, sizeLabel);
    const { data } = await api.post(`/products/${productId}/variants`, {
      sku: generated,
      sizeLabel: sizeLabel.trim() || undefined,
      colorLabel: colorLabel.trim() || undefined,
      initialOnHand: Number(initialOnHand || 0),
      price: unitPrice,
    });
    const row = data.data as VariantRow;
    setVariantId(row.id);
    return row;
  }

  async function ensureSupplierProduct(): Promise<ProductDetail> {
    if (!categoryId) {
      throw new Error("Pick a wholesale category before adding to Wholesale Store.");
    }
    if (!store.data) {
      throw new Error("Create your supplier store first before saving to Wholesale Store.");
    }
    const title = (productName || productType || "Wholesale product").trim();
    const created = (
      await api.post("/wholesale/supplier/products", {
        title,
        code: suggestWholesaleCode(title),
        categoryId,
        description: description?.trim() || undefined,
        details: [productType, category, primaryColor].filter(Boolean).join(" · ") || undefined,
        mrp: Math.round(unitPrice * 1.6),
        variants: [
          {
            sku: sku.trim() || undefined,
            colorLabel: colorLabel.trim() || primaryColor || undefined,
            sizeLabel: sizeLabel.trim() || undefined,
            price: unitPrice,
            mrp: Math.round(unitPrice * 1.6),
            stock: Number(initialOnHand || 0),
          },
        ],
      })
    ).data.data as ProductDetail;

    // Copy analyzed photos into supplier inventory so Live Stock publish works immediately.
    try {
      const analyzed = (await api.get(`/products/${productId}`)).data.data as {
        images?: { url?: string }[];
      };
      for (const img of (analyzed.images || []).slice(0, 5)) {
        const url = img.url || "";
        if (!url.includes("/files/")) continue;
        try {
          const path = `/files/${url.split("/files/")[1]}`;
          const fileBlob = (await api.get(path, { responseType: "blob" })).data as Blob;
          const body = new FormData();
          body.append(
            "file",
            new File([fileBlob], "analysis.jpg", { type: fileBlob.type || "image/jpeg" }),
          );
          await api.post(`/wholesale/supplier/products/${created.id}/images`, body);
        } catch {
          // Skip individual photo copy errors cleanly.
        }
      }
    } catch {
      // Optional image copy.
    }

    if (publishWholesale) {
      try {
        await api.post(`/wholesale/supplier/products/${created.id}/publish`);
      } catch {
        // Remains saved as DRAFT if store isn't active yet.
      }
    }
    return created;
  }

  const publish = useMutation({
    mutationFn: async (): Promise<PublishOutcome> => {
      if (onBeforePublish) {
        await onBeforePublish();
      }
      let wholesaleTitle: string | undefined;
      if (isSupplier && saveToWholesale) {
        const wholesale = await ensureSupplierProduct();
        wholesaleTitle = wholesale.title;
      }
      const sellerVariant = await ensureSellerVariant();

      const channelResults: { channel: string; ok: boolean; message: string }[] = [];
      for (const ch of selectedChannels) {
        try {
          const body: Record<string, unknown> = {
            variantId: sellerVariant.id,
            channel: ch,
            price: unitPrice,
          };
          const res = (await api.post("/oms/listings/sync", body)).data;
          channelResults.push({
            channel: ch,
            ok: true,
            message: res?.message || `Synced to ${ch}`,
          });
        } catch (err) {
          channelResults.push({
            channel: ch,
            ok: false,
            message: apiErrorMessage(err, `Could not sync to ${ch}`),
          });
        }
      }

      const parts = [`Saved SKU ${sellerVariant.sku} (${sellerVariant.onHand} pcs) to Central Inventory`];
      if (wholesaleTitle) {
        parts.push(`added "${wholesaleTitle}" to Wholesale Store`);
      }
      return {
        summary: parts.join(" and ") + ".",
        wholesaleTitle,
        sku: sellerVariant.sku,
        channelResults,
      };
    },
    onSuccess: async (res) => {
      setOutcome(res);
      await qc.invalidateQueries({ queryKey: ["product-variants", productId] });
      await qc.invalidateQueries({ queryKey: ["inventory"] });
      await qc.invalidateQueries({ queryKey: ["oms-listings"] });
      await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
  });

  const rows = variants.data || [];
  const storeMissing = isSupplier && saveToWholesale && store.isFetched && !store.data;
  const allChannelsSelected = selectedChannels.length === LIVE_CHANNELS.length;

  const ctaLabel = useMemo(() => {
    if (publish.isPending) return "Saving stock & publishing…";
    const dest = isSupplier && saveToWholesale ? "Central Inventory + Store" : "Central Inventory";
    if (selectedChannels.length === 0) {
      return `Save stock to ${dest}`;
    }
    const names = selectedChannels.map((c) => c[0] + c.slice(1).toLowerCase()).join(", ");
    return `Save to ${dest} & List on ${names}`;
  }, [publish.isPending, isSupplier, saveToWholesale, selectedChannels]);

  if (planReadOnly) {
    return (
      <section
        id="go-live"
        className="space-y-4 rounded-3xl border border-teal-200 bg-teal-50/40 p-5 dark:border-teal-900 dark:bg-teal-950/20"
      >
        <div>
          <h2 className="text-lg font-semibold">Central Inventory &amp; Publishing</h2>
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Plan ended — you can view stock. Adding inventory, updating stock, and listing stay locked until you recharge.
          </p>
        </div>
        <div className="flex flex-wrap gap-3 text-sm">
          {isSupplier && (
            <Link to="/supplier/inventory" className="text-teal-700 hover:underline">
              Open supplier inventory
            </Link>
          )}
          <Link to="/inventory" className="text-teal-700 hover:underline">
            Open central inventory
          </Link>
        </div>
        <ProductVariantsPanel productId={productId} />
      </section>
    );
  }

  return (
    <section
      id="go-live"
      className="space-y-5 rounded-3xl border border-teal-200 bg-teal-50/40 p-5 dark:border-teal-900 dark:bg-teal-950/20"
    >
      <div>
        <span className="inline-block rounded-full bg-teal-700 px-2.5 py-0.5 text-xs font-semibold text-white">
          Step 2 of 2 · Inventory &amp; Channels
        </span>
        <h2 className="mt-1.5 text-lg font-semibold">Publish to Central Inventory &amp; Marketplaces</h2>
        <p className="text-sm text-slate-600 dark:text-slate-300">
          Tick where you want this product saved and listed. One single stock count powers every marketplace — no
          re-analyzing needed.
        </p>
      </div>

      {/* Part A: Inventory Destinations (Checkboxes) */}
      <div className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
        <p className="flex items-center gap-1.5 text-sm font-semibold text-slate-900 dark:text-slate-100">
          <Layers size={15} className="text-teal-700" />
          1. Where to save stock
        </p>
        <div className="grid gap-2.5 sm:grid-cols-2">
          <label className="flex items-start gap-3 rounded-xl border-2 border-teal-600 bg-teal-50/60 p-3 text-sm dark:bg-teal-950/30">
            <input type="checkbox" checked readOnly className="mt-0.5 h-4 w-4 accent-teal-700" />
            <span>
              <span className="block font-semibold text-teal-950 dark:text-teal-100">
                Central Inventory (Master Stock)
              </span>
              <span className="mt-0.5 block text-xs text-slate-600 dark:text-slate-300">
                Always saved — single warehouse SKU used by Meesho, Flipkart, Amazon &amp; Myntra.
              </span>
            </span>
          </label>

          {isSupplier && (
            <label
              className={`flex cursor-pointer items-start gap-3 rounded-xl border-2 p-3 text-sm transition ${
                saveToWholesale
                  ? "border-teal-600 bg-teal-50/60 dark:bg-teal-950/30"
                  : "border-slate-200 bg-white hover:border-slate-300 dark:border-slate-700 dark:bg-slate-900"
              }`}
            >
              <input
                type="checkbox"
                checked={saveToWholesale}
                onChange={(e) => setSaveToWholesale(e.target.checked)}
                className="mt-0.5 h-4 w-4 accent-teal-700"
              />
              <span>
                <span className="flex items-center gap-1 font-semibold text-slate-900 dark:text-slate-100">
                  <Store size={14} className="text-teal-700" />
                  Wholesale Store (Supplier Inventory)
                </span>
                <span className="mt-0.5 block text-xs text-slate-600 dark:text-slate-300">
                  Also save with photos to your B2B Store for Live Stock &amp; offline Manual bills.
                </span>
              </span>
            </label>
          )}
        </div>

        {isSupplier && saveToWholesale && (
          <div className="space-y-3 border-t border-slate-100 pt-3 dark:border-slate-800">
            {storeMissing && (
              <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-950">
                Create your supplier store before adding wholesale stock.{" "}
                <Link to="/supplier/store" className="font-semibold text-teal-800 underline">
                  Open supplier store
                </Link>
              </p>
            )}
            <div className="grid gap-3 sm:grid-cols-2">
              <label className="text-sm">
                <span className="font-medium text-slate-700 dark:text-slate-200">Wholesale category</span>
                <select
                  value={categoryId}
                  onChange={(e) => setCategoryId(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="">Select category</option>
                  {(categories.data || []).map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className="flex cursor-pointer items-center gap-2 text-sm sm:mt-6">
                <input
                  type="checkbox"
                  checked={publishWholesale}
                  onChange={(e) => setPublishWholesale(e.target.checked)}
                  className="h-4 w-4 accent-teal-700"
                />
                <span>Publish to Live Stock online now</span>
              </label>
            </div>
          </div>
        )}
      </div>

      {/* Part B: Multi-select Marketplaces */}
      <div className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <p className="flex items-center gap-1.5 text-sm font-semibold text-slate-900 dark:text-slate-100">
              <Rocket size={15} className="text-teal-700" />
              2. Marketplaces to list on (optional — pick one or more)
            </p>
            <p className="text-xs text-slate-500">
              Leave all unchecked to save stock first and push to marketplaces later from Order Manager.
            </p>
          </div>
          <button
            type="button"
            onClick={() =>
              setSelectedChannels(allChannelsSelected ? [] : LIVE_CHANNELS.map((c) => c.id))
            }
            className="text-xs font-semibold text-teal-700 hover:underline"
          >
            {allChannelsSelected ? "Clear all" : "Select all ready"}
          </button>
        </div>

        <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
          {LIVE_CHANNELS.map((ch) => {
            const checked = selectedChannels.includes(ch.id);
            return (
              <label
                key={ch.id}
                className={`flex cursor-pointer items-start gap-2.5 rounded-xl border p-3 text-sm transition ${
                  checked
                    ? "border-teal-600 bg-teal-50/70 ring-1 ring-teal-200 dark:bg-teal-950/40"
                    : "border-slate-200 hover:border-slate-300 dark:border-slate-700"
                }`}
              >
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => toggleChannel(ch.id)}
                  className="mt-0.5 h-4 w-4 accent-teal-700"
                />
                <span>
                  <span className="block font-semibold">{ch.label}</span>
                  <span className="block text-[11px] text-slate-500">{ch.hint}</span>
                </span>
              </label>
            );
          })}
          <div className="flex items-start gap-2.5 rounded-xl border border-dashed border-slate-200 bg-slate-50/70 p-3 text-sm opacity-70 dark:border-slate-700 dark:bg-slate-950/40">
            <input type="checkbox" disabled className="mt-0.5 h-4 w-4" />
            <span>
              <span className="flex items-center gap-1.5 font-semibold text-slate-600 dark:text-slate-300">
                Myntra
                <span className="rounded-full bg-amber-100 px-1.5 py-0.5 text-[10px] font-medium text-amber-800">
                  Soon
                </span>
              </span>
              <span className="block text-[11px] text-slate-500">Partner credentials required</span>
            </span>
          </div>
        </div>
      </div>

      {/* Part C: Variant, Stock & Price + Single Unified Primary CTA */}
      <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
        <p className="text-sm font-semibold text-slate-900 dark:text-slate-100">
          3. SKU, size, colour, stock &amp; selling price
        </p>

        {rows.length > 0 && (
          <label className="block text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">
              Use an existing Central Inventory variant (or leave blank to create a new SKU)
            </span>
            <select
              value={variantId}
              onChange={(e) => setVariantId(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="">Create new SKU from fields below</option>
              {rows.map((row) => (
                <option key={row.id} value={row.id}>
                  {row.sku} · {row.colorLabel || "Default"} / {row.sizeLabel || "Free"} · {row.onHand} pcs
                </option>
              ))}
            </select>
          </label>
        )}

        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">SKU (auto if blank)</span>
            <input
              value={sku}
              onChange={(e) => setSku(e.target.value)}
              placeholder="Auto-generated"
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>
          <label className="text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">Size</span>
            <input
              value={sizeLabel}
              onChange={(e) => setSizeLabel(e.target.value)}
              placeholder="e.g. M or 2-3Y"
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>
          <label className="text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">Colour</span>
            <input
              value={colorLabel}
              onChange={(e) => setColorLabel(e.target.value)}
              placeholder="e.g. Pink"
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>
          <label className="text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">Stock qty</span>
            <input
              type="number"
              min={0}
              value={initialOnHand}
              onChange={(e) => setInitialOnHand(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>
          <label className="text-xs">
            <span className="font-medium text-slate-600 dark:text-slate-300">Selling Price (₹)</span>
            <input
              type="number"
              min={0}
              value={price}
              onChange={(e) => setPrice(e.target.value)}
              placeholder="499"
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </label>
        </div>

        <button
          type="button"
          disabled={publish.isPending || (isSupplier && saveToWholesale && (storeMissing || !categoryId))}
          onClick={() => publish.mutate()}
          className="w-full rounded-xl bg-teal-700 px-4 py-3 text-sm font-semibold text-white shadow-sm hover:bg-teal-800 disabled:opacity-60"
        >
          {ctaLabel}
        </button>

        {publish.isError && (
          <p className="rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
            {apiErrorMessage(publish.error)}
          </p>
        )}

        {outcome && (
          <div className="space-y-2 rounded-xl border border-teal-200 bg-teal-50/60 p-3 text-sm dark:border-teal-800 dark:bg-teal-950/30">
            <p className="flex items-start gap-2 font-medium text-teal-900 dark:text-teal-100">
              <CheckCircle2 size={16} className="mt-0.5 shrink-0 text-teal-700" />
              <span>{outcome.summary}</span>
            </p>
            {outcome.channelResults.length > 0 && (
              <ul className="space-y-1 pl-6 text-xs">
                {outcome.channelResults.map((r) => (
                  <li key={r.channel} className="flex items-start gap-1.5">
                    {r.ok ? (
                      <CheckCircle2 size={13} className="mt-0.5 shrink-0 text-emerald-600" />
                    ) : (
                      <AlertTriangle size={13} className="mt-0.5 shrink-0 text-amber-600" />
                    )}
                    <span className={r.ok ? "text-emerald-800 dark:text-emerald-200" : "text-amber-900 dark:text-amber-200"}>
                      <strong>{r.channel}:</strong> {r.message}
                      {!r.ok && (
                        <>
                          {" "}
                          <Link to="/marketplaces" className="font-semibold text-teal-800 underline">
                            Connect {r.channel}
                          </Link>
                        </>
                      )}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}
      </div>

      {/* Quick navigation links */}
      <div className="flex flex-wrap gap-x-4 gap-y-2 text-xs font-medium">
        <Link to="/inventory" className="text-teal-700 hover:underline">
          Open Central Inventory
        </Link>
        {isSupplier && (
          <Link to="/supplier/inventory" className="text-teal-700 hover:underline">
            Open Wholesale Store Inventory
          </Link>
        )}
        <Link to="/marketplaces" className="text-teal-700 hover:underline">
          Connect marketplace accounts
        </Link>
        <Link to="/extension" className="text-teal-700 hover:underline">
          Chrome autofill (Meesho)
        </Link>
        <Link to="/orders" className="text-teal-700 hover:underline">
          Order Manager listings
        </Link>
      </div>

      {/* Collapsible existing variants manager so the page stays uncluttered */}
      <details className="rounded-2xl border border-slate-200 bg-white dark:border-slate-700 dark:bg-slate-900">
        <summary className="flex cursor-pointer list-none items-center justify-between px-4 py-3 text-sm font-semibold text-slate-800 dark:text-slate-100">
          <span>Manage additional sizes / variants ({rows.length})</span>
          <ChevronDown size={16} className="text-slate-400" />
        </summary>
        <div className="border-t border-slate-100 p-4 dark:border-slate-800">
          <ProductVariantsPanel productId={productId} />
        </div>
      </details>
    </section>
  );
}
