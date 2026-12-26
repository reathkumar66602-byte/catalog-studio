import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import axios from "axios";
import { Camera, ChevronDown, ChevronUp, FileText, Pencil, Plus, Sparkles, Trash2, Upload } from "lucide-react";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { CameraCaptureModal } from "../../components/CameraCaptureModal";
import { optimizeUploadImage } from "../../components/imageOptimize";
import { useCameraCapture } from "../../components/useCameraCapture";
import { useI18n } from "../../i18n/LanguageProvider";
import type { Product } from "../../types";
import { ManualBillPanel } from "./ManualBillPanel";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";
import {
  formatInr,
  priceRange,
  type PageResult,
  type ProductAutofill,
  type ProductCard,
  type ProductDetail,
  type WholesaleCategory,
  isStoreSeatSession,
  type WholesaleStore,
} from "./wholesale";

const inputClass =
  "w-full rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-sm outline-none focus:border-teal-600 focus:ring-2 focus:ring-teal-100 dark:border-slate-700 dark:bg-slate-900";

type VariantRow = { colorLabel: string; colorHex: string; sizeLabel: string; price: string; mrp: string; stock: string };

const blankVariant = (): VariantRow => ({ colorLabel: "", colorHex: "", sizeLabel: "", price: "", mrp: "", stock: "0" });

/** Short product code from AI title when the user left code blank. */
function suggestProductCode(title: string): string {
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

const STATUS_STYLE: Record<string, string> = {
  ACTIVE: "bg-teal-100 text-teal-800",
  DRAFT: "bg-amber-100 text-amber-800",
  ARCHIVED: "bg-slate-200 text-slate-700",
};

export function SupplierInventoryPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const planReadOnly = usePlanReadOnly();
  const fromProductId = searchParams.get("fromProductId") || "";
  const fromShootId = searchParams.get("fromShootId") || "";
  const [showForm, setShowForm] = useState(Boolean(fromProductId || fromShootId));
  const [showManualBill, setShowManualBill] = useState(false);
  const [manualProductId, setManualProductId] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<string | null>(null);

  useEffect(() => {
    if (fromProductId || fromShootId) {
      setShowManualBill(false);
      setShowForm(true);
    }
  }, [fromProductId, fromShootId]);

  const store = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () => ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    retry: false,
  });

  const products = useQuery({
    queryKey: ["ws-my-products", page],
    queryFn: async () =>
      (await api.get("/wholesale/supplier/products", { params: { page, size: 20 } })).data.data as PageResult<ProductCard>,
    retry: false,
  });

  const publish = useMutation({
    mutationFn: (id: string) => api.post(`/wholesale/supplier/products/${id}/publish`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ws-my-products"] }),
  });
  const unpublish = useMutation({
    mutationFn: (id: string) => api.post(`/wholesale/supplier/products/${id}/unpublish`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ws-my-products"] }),
  });
  const archive = useMutation({
    mutationFn: (id: string) => api.delete(`/wholesale/supplier/products/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["ws-my-products"] }),
  });
  const remove = useMutation({
    mutationFn: (id: string) => api.delete(`/wholesale/supplier/products/${id}/permanent`),
    onSuccess: (_data, id) => {
      setExpanded((current) => (current === id ? null : current));
      setEditingId((current) => (current === id ? null : current));
      return qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
  });

  const openManualBill = (productId?: string) => {
    setManualProductId(productId || "");
    setShowForm(false);
    setShowManualBill(true);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const status = axios.isAxiosError(products.error) ? products.error.response?.status : undefined;
  const items = products.data?.items || [];
  const seatOnly = Boolean(store.data?.memberRole && store.data.memberRole !== "OWNER") || isStoreSeatSession();

  if (status === 402 || status === 403 || status === 404 || (store.isSuccess && !store.data)) {
    const needsPlan = status === 403 && !seatOnly;
    const noPermission = status === 403 && seatOnly;
    const ownerPlanInactive = status === 402;
    return (
      <div className="mx-auto max-w-2xl space-y-3 rounded-2xl border border-slate-200 bg-white p-6 text-sm shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <p className="text-lg font-semibold text-slate-900 dark:text-slate-100">
          {ownerPlanInactive
            ? "Store plan is inactive"
            : noPermission
              ? "You do not have access to inventory"
              : needsPlan
                ? t("store.planRequiredTitle")
                : t("supplierInv.createStoreFirst")}
        </p>
        <p className="text-slate-600 dark:text-slate-400">
          {ownerPlanInactive
            ? "This store seat uses the owner’s supplier plan. Ask the store owner to recharge."
            : noPermission
              ? "Your store role cannot open products or stock. Ask the store owner if you need Inventory clerk or Store manager access."
              : needsPlan
                ? t("store.planRequiredBody")
                : "Set up your supplier store to add products, manage stock, and create manual bills."}
        </p>
        <Link
          to={needsPlan ? "/subscription" : "/supplier/store"}
          className="inline-block rounded-xl bg-teal-700 px-4 py-2.5 font-semibold text-white hover:bg-teal-800"
        >
          {needsPlan ? t("common.viewPlans") : t("supplierInv.openStore")}
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-5xl space-y-5">
      {planReadOnly && <PlanReadOnlyBanner />}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">{t("supplierInv.title")}</h1>
          <p className="text-sm text-slate-500">{t("supplierInv.subtitle")}</p>
          <p className="mt-1 text-xs leading-5 text-slate-500">
            Save to inventory to sell offline (Manual bill). Publish when you want it on Live Stock online. Remove from Live
            Stock keeps offline sales. Archive stops both.
          </p>
          {store.data?.storeName && (
            <p className="mt-1 text-sm font-medium text-teal-800 dark:text-teal-300">Store: {store.data.storeName}</p>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {!planReadOnly && (
          <button
            type="button"
            onClick={() => openManualBill()}
            className="inline-flex items-center gap-2 rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 hover:bg-teal-50 dark:text-teal-300 dark:hover:bg-teal-950/40"
          >
            <FileText size={16} /> Manual bill
          </button>
          )}
          {!planReadOnly && (
          <button
            type="button"
            onClick={() => {
              setShowManualBill(false);
              setShowForm((v) => !v);
            }}
            className="inline-flex items-center gap-2 rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-800"
          >
            <Plus size={16} /> {showForm ? t("common.close") : t("supplierInv.addProduct")}
          </button>
          )}
        </div>
      </div>

      {showManualBill && !planReadOnly && (
        <ManualBillPanel
          initialProductId={manualProductId}
          onCancel={() => {
            setShowManualBill(false);
            setManualProductId("");
          }}
          onDone={() => setManualProductId("")}
        />
      )}

      {showForm && !planReadOnly && (
        <ProductForm
          initialProductId={fromProductId}
          initialShootId={fromShootId}
          onDone={async () => {
            setShowForm(false);
            if (fromProductId || fromShootId) {
              setSearchParams({}, { replace: true });
            }
            await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
          }}
        />
      )}

      {editingId && !planReadOnly && (
        <EditProductPanel
          productId={editingId}
          onCancel={() => setEditingId(null)}
          onDone={async () => {
            setEditingId(null);
            await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
          }}
        />
      )}

      {products.isLoading && <p className="text-sm text-slate-500">{t("supplierInv.loading")}</p>}
      {products.isError && <p className="text-sm text-red-600">{apiErrorMessage(products.error)}</p>}
      {(publish.isError || unpublish.isError || archive.isError || remove.isError) && (
        <p className="text-sm text-red-600">
          {apiErrorMessage(publish.error || unpublish.error || archive.error || remove.error)}
        </p>
      )}

      {!products.isLoading && items.length === 0 && !showForm && !showManualBill && !editingId && (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-10 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
          {t("supplierInv.empty")}
        </div>
      )}

      <div className="space-y-3">
        {items.map((product) => (
          <div key={product.id} className="rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
            <div className="flex flex-wrap items-center gap-3 p-3">
              <div className="h-16 w-14 shrink-0 overflow-hidden rounded-lg bg-slate-100 dark:bg-slate-800">
                {product.primaryImageUrl && <img src={product.primaryImageUrl} alt="" className="h-full w-full object-cover" />}
              </div>
              <div className="min-w-0 flex-1">
                <p className="truncate font-semibold">{product.title}</p>
                <p className="text-xs text-slate-500">
                  {t("common.code", { code: product.code })} - {product.categoryName} - {priceRange(product.minPrice, product.maxPrice)} -{" "}
                  {t("common.pcs", { count: product.totalStock })}
                  {product.bookedCount > 0 ? ` - ${t("common.booked", { count: product.bookedCount })}` : ""}
                </p>
              </div>
              <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_STYLE[product.status] || "bg-slate-100"}`}>
                {product.status}
              </span>
              <div className="flex items-center gap-2">
                {!planReadOnly && product.status !== "ARCHIVED" && (
                  <button
                    type="button"
                    onClick={() => openManualBill(product.id)}
                    className="rounded-lg border border-teal-700 px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50"
                  >
                    Bill
                  </button>
                )}
                {!planReadOnly && (
                <button
                  type="button"
                  onClick={() => {
                    setShowForm(false);
                    setShowManualBill(false);
                    setEditingId(product.id);
                    window.scrollTo({ top: 0, behavior: "smooth" });
                  }}
                  className="inline-flex items-center gap-1 rounded-lg border px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Pencil size={12} /> Edit
                </button>
                )}
                {!planReadOnly && product.status !== "ACTIVE" && (
                  <button
                    type="button"
                    disabled={publish.isPending}
                    onClick={() => publish.mutate(product.id)}
                    className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                  >
                    {t("supplierInv.publish")}
                  </button>
                )}
                {!planReadOnly && product.status === "ACTIVE" && (
                  <button
                    type="button"
                    disabled={unpublish.isPending}
                    onClick={() => {
                      if (
                        window.confirm(
                          "Remove from Live Stock? Buyers will not see it online. You can still sell it with Manual bill.",
                        )
                      ) {
                        unpublish.mutate(product.id);
                      }
                    }}
                    className="rounded-lg border border-amber-300 px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-50 disabled:opacity-50"
                  >
                    Remove from Live Stock
                  </button>
                )}
                {!planReadOnly && product.status !== "ARCHIVED" && (
                  <button
                    type="button"
                    disabled={archive.isPending || remove.isPending}
                    onClick={() => {
                      if (
                        window.confirm(
                          "Archive this product? It leaves Live Stock and cannot be billed offline until you Publish again.",
                        )
                      ) {
                        archive.mutate(product.id);
                      }
                    }}
                    className="rounded-lg border px-3 py-1.5 text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-50"
                  >
                    Archive
                  </button>
                )}
                {!planReadOnly && (
                <button
                  type="button"
                  disabled={remove.isPending || archive.isPending}
                  onClick={() => {
                    if (
                      window.confirm(
                        "Delete permanently? Photos are removed from storage and this cannot be undone. If the product is on any bill/order, delete is blocked — Archive instead.",
                      )
                    ) {
                      remove.mutate(product.id);
                    }
                  }}
                  className="rounded-lg border border-red-200 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50 disabled:opacity-50"
                >
                  Delete
                </button>
                )}
                <button
                  type="button"
                  aria-label="Toggle stock details"
                  onClick={() => setExpanded((current) => (current === product.id ? null : product.id))}
                  className="rounded-lg border p-1.5 hover:bg-slate-50"
                >
                  {expanded === product.id ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
                </button>
              </div>
            </div>
            {expanded === product.id && <StockPanel productId={product.id} readOnly={planReadOnly} />}
          </div>
        ))}
      </div>

      {products.data && products.data.totalPages > 1 && (
        <div className="flex items-center justify-center gap-3 text-sm">
          <button type="button" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))} className="rounded-lg border px-3 py-1.5 disabled:opacity-40">
            {t("common.previous")}
          </button>
          <span className="text-slate-500">
            {t("common.pageOf", { page: products.data.page + 1, total: products.data.totalPages })}
          </span>
          <button type="button" disabled={!products.data.hasNext} onClick={() => setPage((p) => p + 1)} className="rounded-lg border px-3 py-1.5 disabled:opacity-40">
            {t("common.next")}
          </button>
        </div>
      )}
    </div>
  );
}

function StockPanel({ productId, readOnly }: { productId: string; readOnly?: boolean }) {
  const { t } = useI18n();
  const qc = useQueryClient();
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [photoMessage, setPhotoMessage] = useState("");
  const [cameraTaken, setCameraTaken] = useState(0);
  const camera = useCameraCapture();

  const detail = useQuery({
    queryKey: ["ws-my-product", productId],
    queryFn: async () => (await api.get(`/wholesale/supplier/products/${productId}`)).data.data as ProductDetail,
  });

  const adjust = useMutation({
    mutationFn: (payload: { variantId: string; onHand: number }) =>
      api.post(`/wholesale/supplier/variants/${payload.variantId}/stock`, { onHand: payload.onHand }),
    onSuccess: async () => {
      setDrafts({});
      await qc.invalidateQueries({ queryKey: ["ws-my-product", productId] });
      await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
  });

  const addPhoto = useMutation({
    mutationFn: async (files: File[]) => {
      for (const file of files) {
        const body = new FormData();
        body.append("file", file);
        await api.post(`/wholesale/supplier/products/${productId}/images`, body);
      }
    },
    onSuccess: async () => {
      setPhotoMessage("Photos uploaded");
      await qc.invalidateQueries({ queryKey: ["ws-my-product", productId] });
      await qc.invalidateQueries({ queryKey: ["ws-my-products"] });
    },
    onError: () => setPhotoMessage(""),
  });

  if (detail.isLoading) return <p className="border-t px-4 py-3 text-sm text-slate-500">{t("supplierInv.loading")}</p>;
  if (detail.isError || !detail.data) return <p className="border-t px-4 py-3 text-sm text-red-600">{apiErrorMessage(detail.error)}</p>;
  const data = detail.data;
  const remainingPhotoSlots = Math.max(0, 10 - data.images.length - cameraTaken);

  return (
    <div className="space-y-3 border-t border-slate-100 p-4 dark:border-slate-800">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[560px] text-left text-sm">
          <thead className="text-xs text-slate-500">
            <tr>
              <th className="py-1">{t("common.sku")}</th>
              <th>{t("common.colourSize")}</th>
              <th>{t("common.price")}</th>
              <th>{t("common.onHand")}</th>
              <th>{t("common.reserved")}</th>
              <th>{t("common.available")}</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {data.variants.map((variant) => {
              const draft = drafts[variant.id] ?? String(variant.onHand ?? 0);
              return (
                <tr key={variant.id} className="border-t border-slate-100 dark:border-slate-800">
                  <td className="py-1.5 font-mono text-xs">{variant.sku}</td>
                  <td>
                    {variant.colorLabel} / {variant.sizeLabel}
                  </td>
                  <td>{formatInr(variant.price)}</td>
                  <td>
                    {readOnly ? (
                      <span>{variant.onHand ?? 0}</span>
                    ) : (
                      <input
                        type="number"
                        min={variant.reserved ?? 0}
                        value={draft}
                        onChange={(e) => setDrafts((d) => ({ ...d, [variant.id]: e.target.value }))}
                        className="w-24 rounded-lg border px-2 py-1 dark:border-slate-700 dark:bg-slate-900"
                      />
                    )}
                  </td>
                  <td>{variant.reserved ?? 0}</td>
                  <td>{variant.available}</td>
                  <td className="text-right">
                    {!readOnly && (
                    <button
                      type="button"
                      disabled={adjust.isPending || Number(draft) === variant.onHand || draft === ""}
                      onClick={() => adjust.mutate({ variantId: variant.id, onHand: Number(draft) })}
                      className="rounded-lg bg-teal-700 px-3 py-1 text-xs font-semibold text-white disabled:opacity-40"
                    >
                      {t("common.save")}
                    </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {adjust.isError && <p className="text-sm text-red-600">{apiErrorMessage(adjust.error)}</p>}

      <div className="flex flex-wrap items-center gap-3 text-sm">
        <span className="text-slate-500">{data.images.length} photo(s)</span>
        {!readOnly && (
        <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-teal-200 px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50">
          <Upload size={14} /> Add photos
          <input
            type="file"
            accept="image/jpeg,image/png,image/webp"
            multiple
            className="hidden"
            onChange={(e) => {
              const files = Array.from(e.target.files || []);
              e.target.value = "";
              if (files.length) addPhoto.mutate(files);
            }}
          />
        </label>
        )}
        {!readOnly && (
        <button
          type="button"
          disabled={addPhoto.isPending || remainingPhotoSlots <= 0}
          onClick={() => {
            setCameraTaken(0);
            void camera.openCamera();
          }}
          className="inline-flex items-center gap-2 rounded-lg border border-teal-200 px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50 disabled:opacity-40"
        >
          <Camera size={14} /> {t("analyze.useCamera")}
        </button>
        )}
        {addPhoto.isPending && <span className="text-slate-500">Uploading...</span>}
        {photoMessage && <span className="text-teal-800">{photoMessage}</span>}
        {addPhoto.isError && <span className="text-red-600">{apiErrorMessage(addPhoto.error)}</span>}
      </div>

      {!readOnly && (
      <CameraCaptureModal
        open={camera.open}
        stream={camera.stream}
        startError={camera.startError}
        remainingSlots={remainingPhotoSlots}
        onClose={() => {
          camera.close();
          setCameraTaken(0);
        }}
        onRetryLive={camera.retryLive}
        onCapture={(file) => {
          setCameraTaken((count) => count + 1);
          addPhoto.mutate([file]);
        }}
      />
      )}
    </div>
  );
}

function EditProductPanel({
  productId,
  onCancel,
  onDone,
}: {
  productId: string;
  onCancel: () => void;
  onDone: () => void | Promise<void>;
}) {
  const { t } = useI18n();
  const detail = useQuery({
    queryKey: ["ws-product-edit", productId],
    queryFn: async () => (await api.get(`/wholesale/supplier/products/${productId}`)).data.data as ProductDetail,
  });
  const categories = useQuery({
    queryKey: ["ws-categories"],
    queryFn: async () => (await api.get("/wholesale/categories")).data.data as WholesaleCategory[],
    staleTime: 60_000,
  });
  const [title, setTitle] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [mrp, setMrp] = useState("");
  const [description, setDescription] = useState("");
  const [details, setDetails] = useState("");
  const [ready, setReady] = useState(false);

  useEffect(() => {
    if (!detail.data || ready) return;
    setTitle(detail.data.title || "");
    setCategoryId(detail.data.category?.id || "");
    setMrp(detail.data.mrp != null ? String(detail.data.mrp) : "");
    setDescription(detail.data.description || "");
    setDetails(detail.data.details || "");
    setReady(true);
  }, [detail.data, ready]);

  const save = useMutation({
    mutationFn: async () =>
      api.put(`/wholesale/supplier/products/${productId}`, {
        title: title.trim(),
        categoryId: categoryId || undefined,
        description: description.trim(),
        details: details.trim(),
        mrp: mrp === "" ? undefined : Number(mrp),
      }),
    onSuccess: async () => {
      await onDone();
    },
  });

  if (detail.isLoading || !ready) {
    return <p className="text-sm text-slate-500">Loading product…</p>;
  }
  if (detail.isError) {
    return <p className="text-sm text-red-600">{apiErrorMessage(detail.error)}</p>;
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate();
      }}
      className="space-y-4 rounded-2xl border border-teal-200 bg-white p-5 dark:border-teal-900 dark:bg-slate-900"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">Edit product</h2>
        <p className="text-xs text-slate-500">Code: {detail.data?.code} · Status: {detail.data?.status}</p>
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <label className="space-y-1 text-sm sm:col-span-2">
          <span className="font-medium">Title</span>
          <input required maxLength={255} value={title} onChange={(e) => setTitle(e.target.value)} className={inputClass} />
        </label>
        <label className="space-y-1 text-sm">
          <span className="font-medium">{t("common.category")}</span>
          <select required value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className={inputClass}>
            <option value="">Select category</option>
            {(categories.data || []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </label>
        <label className="space-y-1 text-sm">
          <span className="font-medium">MRP (optional)</span>
          <input type="number" min={0} step="0.01" value={mrp} onChange={(e) => setMrp(e.target.value)} className={inputClass} />
        </label>
      </div>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">{t("common.description")}</span>
        <textarea rows={3} maxLength={8000} value={description} onChange={(e) => setDescription(e.target.value)} className={inputClass} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">Product details</span>
        <textarea rows={3} maxLength={8000} value={details} onChange={(e) => setDetails(e.target.value)} className={inputClass} />
      </label>
      <p className="text-xs text-slate-500">
        Stock, sizes, and photos stay in the expand row under each product. Remove from Live Stock keeps offline Manual bill.
        Archive stops online and offline until you Publish again. Delete permanently removes the product and frees photo storage.
      </p>
      {save.isError && <p className="text-sm text-red-600">{apiErrorMessage(save.error)}</p>}
      <div className="flex flex-wrap gap-2">
        <button
          type="submit"
          disabled={save.isPending || !title.trim() || !categoryId}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        >
          {save.isPending ? "Saving…" : "Save changes"}
        </button>
        <button type="button" onClick={onCancel} className="rounded-xl border px-4 py-2 text-sm font-semibold text-slate-700">
          Cancel
        </button>
      </div>
    </form>
  );
}

function ProductForm({
  onDone,
  initialProductId,
  initialShootId,
}: {
  onDone: () => void | Promise<void>;
  initialProductId?: string;
  initialShootId?: string;
}) {
  const { t } = useI18n();
  const [title, setTitle] = useState("");
  const [code, setCode] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [mrp, setMrp] = useState("");
  const [description, setDescription] = useState("");
  const [details, setDetails] = useState("");
  const [variants, setVariants] = useState<VariantRow[]>([blankVariant()]);
  const [files, setFiles] = useState<File[]>([]);
  const [publishNow, setPublishNow] = useState(false);
  const [aiAutofill, setAiAutofill] = useState(true);
  const [progress, setProgress] = useState("");
  const [aiMessage, setAiMessage] = useState("");
  const [aiError, setAiError] = useState("");
  const [selectedAnalysisId, setSelectedAnalysisId] = useState("");
  const [importing, setImporting] = useState(false);
  const camera = useCameraCapture();
  const [bulk, setBulk] = useState({ colorLabel: "", colorHex: "", sizes: "S, M, L, XL", price: "", stock: "10" });
  const autofillSeq = useRef(0);
  const filesRef = useRef<File[]>([]);
  const importedInitRef = useRef("");

  const categories = useQuery({
    queryKey: ["ws-categories"],
    queryFn: async () => (await api.get("/wholesale/categories")).data.data as WholesaleCategory[],
    staleTime: 60_000,
  });

  const analyzedProducts = useQuery({
    queryKey: ["analyzed-products-for-import"],
    queryFn: async () => ((await api.get("/products", { params: { page: 0, size: 40 } })).data.data?.content || []) as Product[],
    staleTime: 30_000,
  });

  async function fetchStoredFilesFromUrls(urls: string[], prefix: string): Promise<File[]> {
    const out: File[] = [];
    for (let i = 0; i < urls.slice(0, 6).length; i += 1) {
      const url = urls[i];
      if (!url) continue;
      try {
        const path = url.includes("/files/") ? `/files/${url.split("/files/")[1]}` : url;
        const blob = (await api.get(path, { responseType: "blob" })).data as Blob;
        const mime = blob.type || "image/jpeg";
        const ext = mime.includes("png") ? "png" : mime.includes("webp") ? "webp" : "jpg";
        out.push(new File([blob], `${prefix}-${i + 1}.${ext}`, { type: mime }));
      } catch {
        // Keep importing remaining images cleanly.
      }
    }
    return out;
  }

  function pickCategoryForAnalyzed(product: Product): string {
    const list = categories.data || [];
    if (list.length === 0) return "";
    const needle = `${product.category || ""} ${product.subcategory || ""} ${product.productType || ""} ${product.gender || ""}`.toLowerCase();
    const match =
      list.find((c) => needle && (needle.includes(c.name.toLowerCase()) || needle.includes(c.slug.replace(/-/g, " ")))) ||
      list.find((c) => /kid|child|boy|girl/i.test(needle) && /kid/i.test(`${c.name} ${c.slug}`)) ||
      list.find((c) => /women|ladies|saree|kurti|lehenga/i.test(needle) && /ladies|women/i.test(`${c.name} ${c.slug}`)) ||
      list.find((c) => /\bmen\b|mens|shirt|kurta/i.test(needle) && /men/i.test(`${c.name} ${c.slug}`)) ||
      list[0];
    return match?.id || "";
  }

  async function importAnalyzedProduct(productId: string) {
    if (!productId) return;
    setSelectedAnalysisId(productId);
    setImporting(true);
    setAiError("");
    setAiMessage("Loading analyzed product (no re-analysis)…");
    try {
      const full = (await api.get(`/products/${productId}`)).data.data as Product;
      const resolvedTitle = (full.titles?.find((tRow) => tRow.selected)?.title || full.name || full.productType || "").trim();
      if (resolvedTitle) {
        setTitle(resolvedTitle);
        setCode((curr) => curr.trim() || suggestProductCode(resolvedTitle));
      }
      if (full.description?.trim()) setDescription(full.description.trim());
      const detailLines = [
        full.material ? `Material: ${full.material}` : "",
        full.pattern ? `Pattern: ${full.pattern}` : "",
        full.sleeveType ? `Sleeve: ${full.sleeveType}` : "",
        full.neckType ? `Neck: ${full.neckType}` : "",
        full.collarType ? `Collar: ${full.collarType}` : "",
        full.fit ? `Fit: ${full.fit}` : "",
        full.occasion ? `Occasion: ${full.occasion}` : "",
        full.style ? `Style: ${full.style}` : "",
        full.gender ? `Gender: ${full.gender}` : "",
      ].filter(Boolean);
      if (detailLines.length > 0) setDetails(detailLines.join("\n"));
      const matchedCat = pickCategoryForAnalyzed(full);
      if (matchedCat) setCategoryId(matchedCat);
      if (full.primaryColor?.trim()) {
        const color = full.primaryColor.trim();
        setBulk((curr) => ({ ...curr, colorLabel: color }));
        setVariants((rows) =>
          rows.map((row, idx) => (idx === 0 && !row.colorLabel.trim() ? { ...row, colorLabel: color } : row)),
        );
      }
      const urls = (full.images || []).map((img) => img.url).filter(Boolean);
      const importedFiles = await fetchStoredFilesFromUrls(urls, "analyzed");
      if (importedFiles.length > 0) {
        filesRef.current = importedFiles;
        setFiles(importedFiles);
      }
      // Already analyzed — disable auto re-analysis so we never pay/wait twice.
      setAiAutofill(false);
      setAiMessage("Imported from existing analysis — zero re-analysis needed. Set price & stock and save.");
    } catch (err) {
      setAiMessage("");
      setAiError(apiErrorMessage(err, "Could not load analyzed product"));
    } finally {
      setImporting(false);
    }
  }

  async function importShootPhotos(shootId: string) {
    if (!shootId) return;
    setImporting(true);
    setAiError("");
    setAiMessage("Loading generated shoot photos…");
    try {
      const shoot = (await api.get(`/shoots/${shootId}`)).data.data as {
        images?: { id: string; kind: string; url: string }[];
      };
      const urls = (shoot.images || []).map((img) => img.url).filter(Boolean);
      const importedFiles = await fetchStoredFilesFromUrls(urls, "shoot");
      if (importedFiles.length > 0) {
        await onPhotosSelected(importedFiles, "replace");
      } else {
        setAiMessage("");
        setAiError("No generated photos found on that shoot.");
      }
    } catch (err) {
      setAiMessage("");
      setAiError(apiErrorMessage(err, "Could not load shoot photos"));
    } finally {
      setImporting(false);
    }
  }

  useEffect(() => {
    const key = initialProductId ? `p:${initialProductId}` : initialShootId ? `s:${initialShootId}` : "";
    if (!key || importedInitRef.current === key) return;
    if (initialProductId && !categories.isSuccess) return;
    importedInitRef.current = key;
    if (initialProductId) {
      void importAnalyzedProduct(initialProductId);
    } else if (initialShootId) {
      void importShootPhotos(initialShootId);
    }
  }, [initialProductId, initialShootId, categories.isSuccess]);

  const create = useMutation({
    mutationFn: async () => {
      setProgress("Creating product...");
      const created = (
        await api.post("/wholesale/supplier/products", {
          title: title.trim(),
          code: code.trim(),
          categoryId,
          description: description.trim() || undefined,
          details: details.trim() || undefined,
          mrp: mrp ? Number(mrp) : undefined,
          variants: variants.map((v) => ({
            colorLabel: v.colorLabel.trim() || undefined,
            colorHex: v.colorHex || undefined,
            sizeLabel: v.sizeLabel.trim() || undefined,
            price: Number(v.price),
            mrp: v.mrp ? Number(v.mrp) : undefined,
            stock: Number(v.stock) || 0,
          })),
        })
      ).data.data as ProductDetail;

      for (let index = 0; index < files.length; index += 1) {
        setProgress(`Uploading photo ${index + 1} of ${files.length}...`);
        const body = new FormData();
        body.append("file", files[index]);
        await api.post(`/wholesale/supplier/products/${created.id}/images`, body);
      }
      if (publishNow && files.length > 0) {
        setProgress("Publishing...");
        await api.post(`/wholesale/supplier/products/${created.id}/publish`);
      }
      return created;
    },
    onSuccess: async () => {
      setProgress("");
      await onDone();
    },
    onError: () => setProgress(""),
  });

  const autofill = useMutation({
    mutationFn: async (selected: File[]) => {
      const body = new FormData();
      selected.slice(0, 3).forEach((file) => body.append("images", file));
      return (await api.post("/wholesale/supplier/products/autofill", body)).data.data as ProductAutofill;
    },
  });

  function applyAutofill(suggestion: ProductAutofill) {
    if (suggestion.title?.trim()) setTitle((current) => current.trim() || suggestion.title!.trim());
    if (suggestion.description?.trim()) setDescription((current) => current.trim() || suggestion.description!.trim());
    if (suggestion.details?.trim()) setDetails((current) => current.trim() || suggestion.details!.trim());
    if (suggestion.categoryId) setCategoryId((current) => current || suggestion.categoryId!);
    const color = suggestion.primaryColor?.trim() || "";
    const hex = suggestion.colorHex || "";
    if (color || hex) {
      setBulk((current) => ({
        ...current,
        colorLabel: current.colorLabel.trim() || color,
        colorHex: current.colorHex || hex,
      }));
      setVariants((rows) => {
        if (rows.length === 0) return rows;
        const [first, ...rest] = rows;
        if (first.colorLabel.trim()) return rows;
        return [{ ...first, colorLabel: color || first.colorLabel, colorHex: hex || first.colorHex }, ...rest];
      });
    }
    setCode((current) => (current.trim() ? current : suggestion.title?.trim() ? suggestProductCode(suggestion.title) : current));
  }

  async function onPhotosSelected(selected: File[], mode: "replace" | "append" = "replace") {
    const rawImages = selected.filter((file) => file.type.startsWith("image/"));
    const images = await Promise.all(rawImages.map((file) => optimizeUploadImage(file, { maxEdge: 1440, quality: 0.86 })));
    const next =
      mode === "append"
        ? [...filesRef.current, ...images].slice(0, 10)
        : images.slice(0, 10);
    const shouldAutofill = aiAutofill && next.length > 0 && (mode === "replace" || filesRef.current.length === 0);
    filesRef.current = next;
    setFiles(next);
    setAiMessage("");
    setAiError("");
    if (!shouldAutofill) return;
    const seq = ++autofillSeq.current;
    setAiMessage(t("supplierInv.aiAnalyzing"));
    try {
      const suggestion = await autofill.mutateAsync(next);
      if (seq !== autofillSeq.current) return;
      applyAutofill(suggestion);
      setAiError("");
      setAiMessage(t("supplierInv.aiFilled"));
    } catch (error) {
      if (seq !== autofillSeq.current) return;
      setAiMessage("");
      setAiError(apiErrorMessage(error));
    }
  }

  function setVariant(index: number, patch: Partial<VariantRow>) {
    setVariants((rows) => rows.map((row, i) => (i === index ? { ...row, ...patch } : row)));
  }

  function addBulkSizes() {
    const sizes = bulk.sizes
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    if (sizes.length === 0 || !bulk.price) return;
    const rows = sizes.map<VariantRow>((size) => ({
      colorLabel: bulk.colorLabel,
      colorHex: bulk.colorHex,
      sizeLabel: size,
      price: bulk.price,
      mrp: "",
      stock: bulk.stock,
    }));
    setVariants((current) => {
      const onlyBlank = current.length === 1 && !current[0].price && !current[0].colorLabel && !current[0].sizeLabel;
      return onlyBlank ? rows : [...current, ...rows];
    });
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    create.mutate();
  }

  const valid =
    title.trim() && code.trim() && categoryId && variants.length > 0 && variants.every((v) => v.price !== "" && Number(v.price) >= 0);
  const analyzing = autofill.isPending;

  return (
    <form onSubmit={submit} className="space-y-4 rounded-2xl border border-teal-200 bg-white p-5 dark:border-teal-900 dark:bg-slate-900">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">New product</h2>
      </div>
      {(analyzedProducts.data?.length ?? 0) > 0 && (
        <div className="space-y-2 rounded-xl border border-teal-200 bg-teal-50/60 p-3 text-sm dark:border-teal-900 dark:bg-teal-950/30">
          <p className="flex items-center gap-1.5 font-medium text-teal-950 dark:text-teal-100">
            <Sparkles size={15} className="text-teal-700" />
            Reuse an already-analyzed product (no re-analysis needed)
          </p>
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={selectedAnalysisId}
              disabled={importing || create.isPending}
              onChange={(e) => {
                if (e.target.value) void importAnalyzedProduct(e.target.value);
              }}
              className={`${inputClass} max-w-md flex-1`}
            >
              <option value="">Choose an analyzed product to auto-fill details &amp; photos…</option>
              {(analyzedProducts.data || []).map((p) => (
                <option key={p.id} value={p.id}>
                  {(p.name || p.productType || "Untitled").slice(0, 70)}
                  {p.primaryColor ? ` · ${p.primaryColor}` : ""}
                </option>
              ))}
            </select>
            {importing && <span className="text-xs text-teal-800">Importing…</span>}
          </div>
        </div>
      )}
      <div className="grid gap-3 sm:grid-cols-2">
        <label className="space-y-1 text-sm">
          <span className="font-medium">Title</span>
          <input required maxLength={255} value={title} onChange={(e) => setTitle(e.target.value)} className={inputClass} />
        </label>
        <label className="space-y-1 text-sm">
          <span className="font-medium">Product code</span>
          <input required maxLength={60} value={code} onChange={(e) => setCode(e.target.value)} placeholder="KT-101" className={inputClass} />
        </label>
        <label className="space-y-1 text-sm">
          <span className="font-medium">{t("common.category")}</span>
          <select required value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className={inputClass}>
            <option value="">Select category</option>
            {(categories.data || []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </label>
        <label className="space-y-1 text-sm">
          <span className="font-medium">MRP (optional)</span>
          <input type="number" min={0} step="0.01" value={mrp} onChange={(e) => setMrp(e.target.value)} className={inputClass} />
        </label>
      </div>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">{t("common.description")}</span>
        <textarea rows={2} maxLength={8000} value={description} onChange={(e) => setDescription(e.target.value)} className={inputClass} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">Product details (fabric, pack, care, etc.)</span>
        <textarea rows={3} maxLength={8000} value={details} onChange={(e) => setDetails(e.target.value)} className={inputClass} />
      </label>

      <div className="space-y-2">
        <p className="text-sm font-medium">Colour and size variants</p>
        <div className="grid items-end gap-2 rounded-xl bg-teal-50/70 p-3 text-sm dark:bg-teal-950/30 sm:grid-cols-6">
          <input placeholder="Colour" value={bulk.colorLabel} onChange={(e) => setBulk({ ...bulk, colorLabel: e.target.value })} className={inputClass} />
          <input
            type="color"
            aria-label="Colour swatch"
            value={bulk.colorHex || "#cccccc"}
            onChange={(e) => setBulk({ ...bulk, colorHex: e.target.value })}
            className="h-9 w-full rounded-lg border border-slate-200"
          />
          <input placeholder="Sizes: S, M, L" value={bulk.sizes} onChange={(e) => setBulk({ ...bulk, sizes: e.target.value })} className={`${inputClass} sm:col-span-2`} />
          <input type="number" min={0} placeholder="Price" value={bulk.price} onChange={(e) => setBulk({ ...bulk, price: e.target.value })} className={inputClass} />
          <div className="flex gap-2">
            <input type="number" min={0} placeholder="Stock" value={bulk.stock} onChange={(e) => setBulk({ ...bulk, stock: e.target.value })} className={inputClass} />
            <button type="button" onClick={addBulkSizes} className="shrink-0 rounded-lg bg-teal-700 px-3 text-xs font-semibold text-white">
              Add
            </button>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full min-w-[720px] text-left text-sm">
            <thead className="text-xs text-slate-500">
              <tr>
                <th className="py-1">Colour</th>
                <th>Swatch</th>
                <th>Size</th>
                <th>{t("common.price")}</th>
                <th>MRP</th>
                <th>Stock</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {variants.map((row, index) => (
                <tr key={index} className="border-t border-slate-100 dark:border-slate-800">
                  <td className="py-1 pr-2">
                    <input value={row.colorLabel} onChange={(e) => setVariant(index, { colorLabel: e.target.value })} placeholder="Default" className={inputClass} />
                  </td>
                  <td className="pr-2">
                    <input
                      type="color"
                      aria-label="Swatch"
                      value={row.colorHex || "#cccccc"}
                      onChange={(e) => setVariant(index, { colorHex: e.target.value })}
                      className="h-8 w-12 rounded border border-slate-200"
                    />
                  </td>
                  <td className="pr-2">
                    <input value={row.sizeLabel} onChange={(e) => setVariant(index, { sizeLabel: e.target.value })} placeholder="Free" className={inputClass} />
                  </td>
                  <td className="pr-2">
                    <input required type="number" min={0} step="0.01" value={row.price} onChange={(e) => setVariant(index, { price: e.target.value })} className={inputClass} />
                  </td>
                  <td className="pr-2">
                    <input type="number" min={0} step="0.01" value={row.mrp} onChange={(e) => setVariant(index, { mrp: e.target.value })} className={inputClass} />
                  </td>
                  <td className="pr-2">
                    <input required type="number" min={0} value={row.stock} onChange={(e) => setVariant(index, { stock: e.target.value })} className={inputClass} />
                  </td>
                  <td>
                    <button
                      type="button"
                      aria-label="Remove variant"
                      disabled={variants.length === 1}
                      onClick={() => setVariants((rows) => rows.filter((_, i) => i !== index))}
                      className="rounded-lg p-1.5 text-slate-500 hover:bg-red-50 hover:text-red-600 disabled:opacity-30"
                    >
                      <Trash2 size={14} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <button type="button" onClick={() => setVariants((rows) => [...rows, blankVariant()])} className="text-sm font-medium text-teal-700 hover:underline">
          + Add variant row
        </button>
      </div>

      <div className="space-y-2">
        <p className="text-sm font-medium">Photos (up to 10)</p>
        <label className="flex items-start gap-2 text-sm">
          <input
            type="checkbox"
            className="mt-0.5"
            checked={aiAutofill}
            disabled={analyzing || create.isPending}
            onChange={(e) => setAiAutofill(e.target.checked)}
          />
          <span>{t("supplierInv.aiAutofill")}</span>
        </label>
        <div className="flex flex-wrap items-center gap-2">
          <label className={`inline-flex cursor-pointer items-center rounded-lg bg-teal-700 px-3 py-1.5 text-sm font-semibold text-white ${analyzing || create.isPending ? "opacity-50" : ""}`}>
            Choose files
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              multiple
              disabled={analyzing || create.isPending}
              onChange={(e) => {
                const selected = Array.from(e.target.files || []);
                e.target.value = "";
                void onPhotosSelected(selected, "replace");
              }}
              className="hidden"
            />
          </label>
          <button
            type="button"
            disabled={analyzing || create.isPending || files.length >= 10}
            onClick={() => void camera.openCamera()}
            className="inline-flex items-center gap-2 rounded-lg border border-teal-700 bg-white px-3 py-1.5 text-sm font-semibold text-teal-800 disabled:opacity-50 dark:bg-slate-900 dark:text-teal-300"
          >
            <Camera size={14} />
            {t("analyze.useCamera")}
          </button>
          <span className="text-xs text-slate-500">
            {files.length === 0 ? "No file chosen" : `${files.length}/10 selected`}
          </span>
        </div>
        <p className="text-xs leading-5 text-slate-500">{t("analyze.cameraMobileHint")}</p>
        {files.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {files.map((file, index) => (
              <img key={`${file.name}-${file.size}-${index}`} src={URL.createObjectURL(file)} alt="" className="h-16 w-14 rounded-lg object-cover" />
            ))}
          </div>
        )}
        {aiMessage && <p className="text-sm text-teal-800 dark:text-teal-300">{aiMessage}</p>}
        {aiError && (
          <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900" role="status">
            {aiError}
          </p>
        )}
        <label className="flex items-start gap-2 text-sm">
          <input
            type="checkbox"
            className="mt-0.5"
            checked={publishNow}
            onChange={(e) => setPublishNow(e.target.checked)}
          />
          <span>
            Publish to Live Stock online now (needs at least one photo). Leave unchecked to save in inventory and sell
            offline with Manual bill first.
          </span>
        </label>
      </div>

      <CameraCaptureModal
        open={camera.open}
        stream={camera.stream}
        startError={camera.startError}
        remainingSlots={Math.max(0, 10 - files.length)}
        onClose={camera.close}
        onRetryLive={camera.retryLive}
        onCapture={(file) => {
          void onPhotosSelected([file], "append");
        }}
      />

      {create.isError && (
        <p className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
          {apiErrorMessage(create.error)}
        </p>
      )}
      <div className="flex items-center gap-3">
        <button
          type="submit"
          disabled={!valid || create.isPending || analyzing}
          className="rounded-xl bg-teal-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
        >
          {create.isPending ? t("common.saving") : t("review.saveProduct")}
        </button>
        {(progress || (analyzing && aiMessage)) && <span className="text-sm text-slate-500">{progress || aiMessage}</span>}
      </div>
    </form>
  );
}
