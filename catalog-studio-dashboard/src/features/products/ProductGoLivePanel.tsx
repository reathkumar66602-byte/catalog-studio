import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import type { SubscriptionStatus } from "../../types";
import { ProductVariantsPanel } from "../inventory/ProductVariantsPanel";
import { canSupply, type ProductDetail, type WholesaleCategory } from "../wholesale/wholesale";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";

const CHANNELS = ["MEESHO", "AMAZON", "FLIPKART", "MYNTRA"] as const;

type InventoryTarget = "seller" | "supplier";

type VariantRow = {
  id: string;
  sku: string;
  sizeLabel?: string | null;
  colorLabel?: string | null;
  onHand: number;
  available: number;
  price?: number | string | null;
};

function suggestSku(productName: string | undefined, sizeLabel: string) {
  return `CS-${(productName || "ITEM")
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, "-")
    .replace(/^-|-$/g, "")
    .slice(0, 24)}-${sizeLabel || "OS"}`;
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
 * Completes the analysis journey for sellers and suppliers:
 * save product → add stock (seller OMS inventory and/or supplier wholesale) → list on marketplaces.
 */
export function ProductGoLivePanel({
  productId,
  productName,
  primaryColor,
  description,
  productType,
  category,
}: {
  productId: string;
  productName?: string;
  primaryColor?: string;
  description?: string;
  productType?: string;
  category?: string;
}) {
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();
  const [variantId, setVariantId] = useState("");
  const [channel, setChannel] = useState<(typeof CHANNELS)[number]>("MEESHO");
  const [price, setPrice] = useState("");
  const [sku, setSku] = useState("");
  const [sizeLabel, setSizeLabel] = useState("M");
  const [colorLabel, setColorLabel] = useState(primaryColor || "");
  const [initialOnHand, setInitialOnHand] = useState("25");
  const [message, setMessage] = useState("");
  const [target, setTarget] = useState<InventoryTarget>("seller");
  const [categoryId, setCategoryId] = useState("");
  const [publishWholesale, setPublishWholesale] = useState(true);

  useEffect(() => {
    if (primaryColor) setColorLabel((current) => current || primaryColor);
  }, [primaryColor]);

  const sub = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
  });
  const isSupplier = canSupply(sub.data);

  useEffect(() => {
    if (isSupplier) setTarget("supplier");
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
    const needle = `${category || ""} ${productType || ""}`.toLowerCase();
    const match =
      categories.data.find((c) => needle && (c.name.toLowerCase().includes(needle) || c.slug.includes(needle))) ||
      categories.data.find((c) => /apparel|fashion|clothing|kurti|dress/i.test(`${c.name} ${c.slug}`)) ||
      categories.data[0];
    if (match) setCategoryId(match.id);
  }, [isSupplier, categories.data, category, productType, categoryId]);

  const variants = useQuery({
    queryKey: ["product-variants", productId],
    queryFn: async () => (await api.get(`/products/${productId}/variants`)).data.data as VariantRow[],
    enabled: Boolean(productId),
  });

  const unitPrice = useMemo(() => {
    const n = Number(price);
    return Number.isFinite(n) && n >= 0 ? n : 499;
  }, [price]);

  async function ensureSellerVariant(): Promise<VariantRow> {
    const existingId = variantId || variants.data?.[0]?.id;
    if (existingId) {
      const found = variants.data?.find((v) => v.id === existingId);
      if (found) return found;
    }
    const generated = sku.trim() || suggestSku(productName, sizeLabel);
    const { data } = await api.post(`/products/${productId}/variants`, {
      sku: generated,
      sizeLabel: sizeLabel || undefined,
      colorLabel: colorLabel || undefined,
      initialOnHand: Number(initialOnHand || 0),
      price: unitPrice,
    });
    const row = data.data as VariantRow;
    setVariantId(row.id);
    return row;
  }

  async function ensureSupplierProduct(): Promise<ProductDetail> {
    if (!categoryId) {
      throw new Error("Pick a wholesale category before adding to supplier inventory.");
    }
    if (!store.data) {
      throw new Error("Create your supplier store first, then add this analyzed product.");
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

    // Copy analysis photos into supplier inventory so Live Stock publish can succeed.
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
          // Skip individual image failures; product still created.
        }
      }
    } catch {
      // Analysis images optional.
    }

    if (publishWholesale) {
      try {
        await api.post(`/wholesale/supplier/products/${created.id}/publish`);
      } catch {
        // Publish may still require images; product + stock remain as DRAFT.
      }
    }
    return created;
  }

  const quickAdd = useMutation({
    mutationFn: async () => {
      if (target === "supplier") {
        const wholesale = await ensureSupplierProduct();
        // Keep OMS listing path ready: also mirror into seller inventory for this analysis product.
        const sellerVariant = await ensureSellerVariant();
        return { wholesale, sellerVariant };
      }
      const sellerVariant = await ensureSellerVariant();
      return { wholesale: null, sellerVariant };
    },
    onSuccess: async (result) => {
      if (result.wholesale) {
        setMessage(
          `Added to supplier inventory (${result.wholesale.title}). Also mirrored SKU ${result.sellerVariant.sku} for marketplace listing.`,
        );
      } else {
        setMessage(`Added ${result.sellerVariant.sku} to inventory (${result.sellerVariant.onHand} on hand).`);
      }
      await qc.invalidateQueries({ queryKey: ["product-variants", productId] });
      await qc.invalidateQueries({ queryKey: ["inventory"] });
      await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
  });

  const list = useMutation({
    mutationFn: async (id: string) => {
      const body: Record<string, unknown> = {
        variantId: id,
        channel,
      };
      if (price.trim()) body.price = Number(price);
      return (await api.post("/oms/listings/sync", body)).data;
    },
    onSuccess: async (res) => {
      setMessage(res?.message || `Listing sync started for ${channel}.`);
      await qc.invalidateQueries({ queryKey: ["oms-listings"] });
    },
  });

  const addAndList = useMutation({
    mutationFn: async () => {
      if (channel === "MYNTRA") {
        throw new Error("Myntra OMS is not live yet. Choose Meesho, Amazon, or Flipkart.");
      }
      let wholesaleTitle = "";
      if (target === "supplier") {
        const wholesale = await ensureSupplierProduct();
        wholesaleTitle = wholesale.title;
      }
      const sellerVariant = await ensureSellerVariant();
      const body: Record<string, unknown> = { variantId: sellerVariant.id, channel };
      if (price.trim()) body.price = Number(price);
      else body.price = unitPrice;
      const listing = (await api.post("/oms/listings/sync", body)).data;
      return { listing, wholesaleTitle, sku: sellerVariant.sku };
    },
    onSuccess: async (res) => {
      const base = res.listing?.message || `Stock ready and listing sync finished for ${channel}.`;
      setMessage(
        res.wholesaleTitle
          ? `${base} Supplier inventory: ${res.wholesaleTitle} (SKU ${res.sku}).`
          : `${base} SKU ${res.sku}.`,
      );
      await qc.invalidateQueries({ queryKey: ["product-variants", productId] });
      await qc.invalidateQueries({ queryKey: ["inventory"] });
      await qc.invalidateQueries({ queryKey: ["oms-listings"] });
      await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
  });

  const rows = variants.data || [];
  const selected = rows.find((r) => r.id === variantId) || rows[0];
  const storeMissing = isSupplier && store.isFetched && !store.data;

  if (planReadOnly) {
    return (
      <section
        id="go-live"
        className="space-y-4 rounded-3xl border border-teal-200 bg-teal-50/40 p-5 dark:border-teal-900 dark:bg-teal-950/20"
      >
        <div>
          <h2 className="text-lg font-semibold">Inventory</h2>
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Plan ended — you can view stock. Adding inventory, updating stock, and listing stay locked until you recharge.
          </p>
        </div>
        <div className="flex flex-wrap gap-3 text-sm">
          {isSupplier && (
            <Link to="/supplier/inventory" className="text-teal-700">
              Open supplier inventory
            </Link>
          )}
          <Link to="/inventory" className="text-teal-700">
            Open seller inventory
          </Link>
        </div>
        <ProductVariantsPanel productId={productId} />
      </section>
    );
  }

  return (
    <section
      id="go-live"
      className="space-y-4 rounded-3xl border border-teal-200 bg-teal-50/40 p-5 dark:border-teal-900 dark:bg-teal-950/20"
    >
      <div>
        <h2 className="text-lg font-semibold">Central Inventory &amp; Multi-Channel Publishing</h2>
        <p className="text-sm text-slate-600 dark:text-slate-300">
          One master stock for all channels — add stock once here, then push this single analyzed product to Meesho,
          Flipkart, Amazon, Myntra, and (for suppliers) Wholesale Store Inventory without re-analyzing.
        </p>
      </div>

      {isSupplier && (
        <div className="space-y-3 rounded-2xl border border-slate-200 bg-white/80 p-4 dark:border-slate-700 dark:bg-slate-900/60">
          <p className="text-sm font-medium">Where to save stock</p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setTarget("supplier")}
              className={`rounded-xl px-3 py-2 text-sm font-semibold ${
                target === "supplier" ? "bg-teal-700 text-white" : "border border-slate-200 bg-white"
              }`}
            >
              Central Inventory + Wholesale Store
            </button>
            <button
              type="button"
              onClick={() => setTarget("seller")}
              className={`rounded-xl px-3 py-2 text-sm font-semibold ${
                target === "seller" ? "bg-teal-700 text-white" : "border border-slate-200 bg-white"
              }`}
            >
              Central Inventory only (All Marketplaces)
            </button>
          </div>
          {target === "supplier" && (
            <>
              {storeMissing && (
                <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-950">
                  Create your supplier store before adding wholesale stock.{" "}
                  <Link to="/supplier/store" className="font-semibold text-teal-800">
                    Open supplier store
                  </Link>
                </p>
              )}
              <div className="grid gap-3 md:grid-cols-2">
                <label className="text-sm">
                  Wholesale category
                  <select
                    value={categoryId}
                    onChange={(e) => setCategoryId(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
                  >
                    <option value="">Select category</option>
                    {(categories.data || []).map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="flex items-center gap-2 text-sm md:mt-7">
                  <input
                    type="checkbox"
                    checked={publishWholesale}
                    onChange={(e) => setPublishWholesale(e.target.checked)}
                  />
                  Publish on Live Stock when possible
                </label>
              </div>
            </>
          )}
        </div>
      )}

      <div className="grid gap-3 md:grid-cols-5">
        <input
          value={sku}
          onChange={(e) => setSku(e.target.value)}
          placeholder="SKU (auto if empty)"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          value={sizeLabel}
          onChange={(e) => setSizeLabel(e.target.value)}
          placeholder="Size"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          value={colorLabel}
          onChange={(e) => setColorLabel(e.target.value)}
          placeholder="Color"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <input
          type="number"
          min={0}
          value={initialOnHand}
          onChange={(e) => setInitialOnHand(e.target.value)}
          placeholder="Stock"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <button
          type="button"
          disabled={quickAdd.isPending || (target === "supplier" && (storeMissing || !categoryId))}
          onClick={() => quickAdd.mutate()}
          className="rounded-xl bg-teal-700 px-3 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {quickAdd.isPending
            ? "Adding…"
            : target === "supplier"
              ? "Add to supplier inventory"
              : "Add to inventory"}
        </button>
      </div>
      {quickAdd.isError && <p className="text-sm text-red-600">{apiErrorMessage(quickAdd.error)}</p>}

      <div className="grid gap-3 md:grid-cols-[1fr_160px_120px_auto]">
        <select
          value={variantId || selected?.id || ""}
          onChange={(e) => setVariantId(e.target.value)}
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        >
          <option value="">Select OMS variant (auto-created if empty)</option>
          {rows.map((row) => (
            <option key={row.id} value={row.id}>
              {row.sku} · on hand {row.onHand}
            </option>
          ))}
        </select>
        <select
          value={channel}
          onChange={(e) => setChannel(e.target.value as (typeof CHANNELS)[number])}
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        >
          {CHANNELS.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>
        <input
          type="number"
          min={0}
          value={price}
          onChange={(e) => setPrice(e.target.value)}
          placeholder="Price ₹"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
        />
        <button
          type="button"
          disabled={list.isPending || channel === "MYNTRA"}
          onClick={async () => {
            try {
              const row = await ensureSellerVariant();
              list.mutate(row.id);
            } catch (err) {
              setMessage(apiErrorMessage(err, "Could not prepare variant for listing"));
            }
          }}
          className="rounded-xl bg-slate-900 px-3 py-2 text-sm font-semibold text-white disabled:opacity-60"
        >
          {list.isPending ? "Listing…" : "List on channel"}
        </button>
      </div>
      {channel === "MYNTRA" && (
        <p className="text-xs text-amber-800 dark:text-amber-200">
          Myntra OMS is scaffolded but not live until partner merchant credentials are issued. Use Meesho / Amazon /
          Flipkart for now, or open Marketplaces for status.
        </p>
      )}
      {list.isError && <p className="text-sm text-red-600">{apiErrorMessage(list.error)}</p>}

      <button
        type="button"
        disabled={
          addAndList.isPending ||
          channel === "MYNTRA" ||
          (target === "supplier" && (storeMissing || !categoryId))
        }
        onClick={() => addAndList.mutate()}
        className="w-full rounded-xl bg-teal-800 px-4 py-3 text-sm font-semibold text-white disabled:opacity-60"
      >
        {addAndList.isPending
          ? target === "supplier"
            ? "Adding to supplier inventory & listing…"
            : "Adding stock & listing…"
          : target === "supplier"
            ? `One click: supplier inventory + list on ${channel}`
            : `One click: add stock + list on ${channel}`}
      </button>
      {addAndList.isError && (
        <p className="text-sm text-red-600">{apiErrorMessage(addAndList.error)}</p>
      )}
      {message && <p className="text-sm text-teal-800 dark:text-teal-200">{message}</p>}

      <div className="flex flex-wrap gap-3 text-sm">
        {isSupplier && (
          <Link to="/supplier/inventory" className="text-teal-700">
            Open supplier inventory
          </Link>
        )}
        <Link to="/inventory" className="text-teal-700">
          Open seller inventory
        </Link>
        <Link to="/marketplaces" className="text-teal-700">
          Connect accounts
        </Link>
        <Link to="/extension" className="text-teal-700">
          Chrome autofill (Meesho)
        </Link>
        <Link to="/orders" className="text-teal-700">
          Order Manager listings
        </Link>
      </div>

      <ProductVariantsPanel productId={productId} />
    </section>
  );
}
