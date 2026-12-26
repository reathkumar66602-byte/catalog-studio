import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, CheckCircle2, Info, Minus, Phone, Plus } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";
import { useAuth } from "../../store/auth";
import {
  DeliveryAddressFields,
  EMPTY_DELIVERY_ADDRESS,
  deliveryAddressPayload,
  fromBillingAddress,
  isDeliveryAddressReady,
  type DeliveryAddressForm,
} from "./DeliveryAddressFields";
import { formatInr, formatMinPurchase, priceRange, type OrderBillPreview, type ProductDetail, type VariantCell } from "./wholesale";

export function WholesaleProductDetailPage() {
  const { t } = useI18n();
  const { user } = useAuth();
  const { idOrSlug = "" } = useParams();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [color, setColor] = useState<string>("");
  const [imageIndex, setImageIndex] = useState(0);
  const [qty, setQty] = useState<Record<string, number>>({});
  const [note, setNote] = useState("");
  const [mobile, setMobile] = useState("");
  const [couponCode, setCouponCode] = useState("");
  const [preview, setPreview] = useState<OrderBillPreview | null>(null);
  const [address, setAddress] = useState<DeliveryAddressForm>({ ...EMPTY_DELIVERY_ADDRESS });

  const product = useQuery({
    queryKey: ["ws-product", idOrSlug],
    queryFn: async () => (await api.get(`/wholesale/products/${encodeURIComponent(idOrSlug)}`)).data.data as ProductDetail,
  });

  const { data: couponConfig } = useQuery({
    queryKey: ["referral-config"],
    queryFn: async () => (await api.get("/referrals/config")).data.data as { checkoutCouponsEnabled: boolean },
    staleTime: 60_000,
    retry: false,
  });
  const showCoupons = couponConfig?.checkoutCouponsEnabled !== false;

  const { data: storeDiscounts } = useQuery({
    queryKey: ["public-store-discounts"],
    queryFn: async () =>
      (await api.get("/wholesale/public-discounts")).data.data as {
        couponId: string;
        storeSlug: string;
        code: string;
        discountType: string;
        discountValue: number;
      }[],
    enabled: showCoupons,
    staleTime: 60_000,
    retry: false,
  });

  const { data: myRewardCoupons } = useQuery({
    queryKey: ["my-active-reward-coupons"],
    queryFn: async () =>
      (await api.get("/referrals/me/coupons")).data.data as {
        code: string;
        discountType: string;
        discountValue: number;
      }[],
    enabled: showCoupons,
    retry: false,
  });

  const data = product.data;
  const activeColor = color || data?.colors[0]?.label || "";
  const isOwner = Boolean(data?.variants.some((v) => v.onHand !== null && v.onHand !== undefined));

  const variantsByColor = useMemo(() => {
    const map = new Map<string, VariantCell[]>();
    if (!data) return map;
    const order = new Map(data.sizes.map((size, index) => [size, index]));
    for (const variant of data.variants) {
      if (variant.status !== "ACTIVE") continue;
      map.set(variant.colorLabel, [...(map.get(variant.colorLabel) || []), variant]);
    }
    map.forEach((list) => list.sort((a, b) => (order.get(a.sizeLabel) ?? 0) - (order.get(b.sizeLabel) ?? 0)));
    return map;
  }, [data]);

  const lines = useMemo(() => {
    if (!data) return [];
    return data.variants
      .filter((v) => (qty[v.id] || 0) > 0)
      .map((v) => ({ variant: v, quantity: qty[v.id] }));
  }, [data, qty]);
  const totalPcs = lines.reduce((sum, line) => sum + line.quantity, 0);
  const totalAmount = lines.reduce((sum, line) => sum + line.quantity * line.variant.price, 0);

  const minOrderQty = Math.max(1, data?.minOrderQty ?? 1);
  const minOrderAmount = data?.minOrderAmount && data.minOrderAmount > 0 ? Number(data.minOrderAmount) : 0;
  const minPurchaseBadge = formatMinPurchase(minOrderQty, minOrderAmount);
  const missingQty = minOrderQty > 1 ? Math.max(0, minOrderQty - totalPcs) : 0;
  const missingAmount = minOrderAmount > 0 ? Math.max(0, Number((minOrderAmount - totalAmount).toFixed(2))) : 0;
  const meetsMinPurchase = missingQty === 0 && missingAmount === 0;

  useEffect(() => {
    const fromUser = (user as { mobile?: string } | null)?.mobile;
    if (fromUser) setMobile(fromUser);
  }, [user]);

  const billingAddress = useQuery({
    queryKey: ["billing-address"],
    queryFn: async () =>
      (await api.get("/me/billing-address")).data.data as {
        addressLine1?: string;
        addressLine2?: string;
        landmark?: string;
        city?: string;
        state?: string;
        postalCode?: string;
        country?: string;
      },
    retry: false,
  });

  useEffect(() => {
    if (!billingAddress.data) return;
    setAddress((current) =>
      current.addressLine1 || current.city || current.postalCode ? current : fromBillingAddress(billingAddress.data),
    );
  }, [billingAddress.data]);

  const orderPayload = () => ({
    items: lines.map((line) => ({ variantId: line.variant.id, quantity: line.quantity })),
    note: note.trim() || undefined,
    mobile: mobile.trim() || undefined,
    couponCode: couponCode.trim() || undefined,
    ...deliveryAddressPayload(address),
  });

  const previewBill = useMutation({
    mutationFn: async () =>
      (await api.post("/wholesale/buyer/orders/preview", orderPayload())).data.data as OrderBillPreview,
    onSuccess: (bill) => setPreview(bill),
  });

  const place = useMutation({
    mutationFn: async () => (await api.post("/wholesale/buyer/orders", orderPayload())).data,
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["ws-products"] });
      await qc.invalidateQueries({ queryKey: ["ws-buyer-orders"] });
      navigate("/live-stock/orders");
    },
    onError: () => {
      void qc.invalidateQueries({ queryKey: ["ws-product", idOrSlug] });
    },
  });

  useEffect(() => {
    setPreview(null);
  }, [qty, couponCode]);

  function setVariantQty(variant: VariantCell, next: number) {
    const clamped = Math.max(0, Math.min(next, variant.available));
    setQty((current) => ({ ...current, [variant.id]: clamped }));
  }

  function addFullSet() {
    const list = variantsByColor.get(activeColor) || [];
    setQty((current) => {
      const next = { ...current };
      for (const variant of list) {
        if (variant.available > 0) {
          next[variant.id] = Math.min((next[variant.id] || 0) + 1, variant.available);
        }
      }
      return next;
    });
  }

  if (product.isLoading) return <p className="text-sm text-slate-500">{t("wholesaleProduct.loading")}</p>;
  if (product.isError || !data) {
    return (
      <div className="space-y-3">
        <Link to="/live-stock" className="inline-flex items-center gap-1 text-sm text-teal-700">
          <ArrowLeft size={16} /> {t("wholesaleProduct.back")}
        </Link>
        <p className="text-sm text-red-600">{apiErrorMessage(product.error, t("wholesaleProduct.notFound"))}</p>
      </div>
    );
  }

  const storeLabel = data.store.city ? `${data.store.name}, ${data.store.city}` : data.store.name;

  const colorImages = data.images.filter((image) => image.colorLabel && image.colorLabel === activeColor);
  const gallery = colorImages.length > 0 ? colorImages : data.images;
  const mainImage = gallery[Math.min(imageIndex, Math.max(gallery.length - 1, 0))];
  const colorVariants = variantsByColor.get(activeColor) || [];
  const showMrp = data.mrp && data.minPrice && data.mrp > data.minPrice;

  return (
    <div className="mx-auto max-w-6xl space-y-5">
      <Link to="/live-stock" className="inline-flex items-center gap-1 text-sm font-medium text-teal-700 hover:underline">
        <ArrowLeft size={16} /> {t("wholesaleProduct.back")}
      </Link>

      <div className="grid gap-6 lg:grid-cols-[minmax(0,420px)_1fr]">
        <div className="space-y-3">
          <div className="aspect-[3/4] overflow-hidden rounded-2xl border border-slate-200 bg-slate-100 dark:border-slate-800 dark:bg-slate-800">
            {mainImage ? (
              <img src={mainImage.url} alt={data.title} className="h-full w-full object-cover" />
            ) : (
              <div className="flex h-full items-center justify-center text-sm text-slate-400">{t("common.noPhoto")}</div>
            )}
          </div>
          {gallery.length > 1 && (
            <div className="flex gap-2 overflow-x-auto">
              {gallery.map((image, index) => (
                <button
                  key={image.id}
                  type="button"
                  onClick={() => setImageIndex(index)}
                  className={`h-16 w-14 shrink-0 overflow-hidden rounded-lg border-2 ${
                    index === imageIndex ? "border-teal-600" : "border-transparent"
                  }`}
                >
                  <img src={image.url} alt="" className="h-full w-full object-cover" />
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="space-y-5">
          <div>
            <p className="text-xs font-medium uppercase tracking-wide text-teal-700">{data.category.name}</p>
            <h1 className="mt-1 text-2xl font-semibold">{data.title}</h1>
            <p className="mt-1 text-sm text-slate-500">
              {t("common.code", { code: data.code })} - {t("wholesaleProduct.soldBy", { store: storeLabel })}
            </p>
            {data.store.phone && (
              <p className="mt-2 inline-flex items-center gap-1.5 text-sm font-medium text-teal-800 dark:text-teal-300">
                <Phone size={14} />
                <a href={`tel:${data.store.phone}`} className="hover:underline">
                  {data.store.phone}
                </a>
                {data.store.email ? <span className="font-normal text-slate-500">· {data.store.email}</span> : null}
              </p>
            )}
            <p className="mt-3 flex flex-wrap items-baseline gap-3">
              <span className="text-3xl font-bold text-teal-800 dark:text-teal-300">{priceRange(data.minPrice, data.maxPrice)}</span>
              {showMrp && <span className="text-sm text-slate-400 line-through">{formatInr(data.mrp)}</span>}
              <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                {t("common.pcs", { count: data.totalStock })}
              </span>
              {data.bookedCount > 0 && (
                <span className="rounded-full bg-teal-700 px-2.5 py-0.5 text-xs font-semibold text-white">
                  {t("common.booked", { count: data.bookedCount })}
                </span>
              )}
              {minPurchaseBadge && (
                <span className="rounded-full border border-amber-300 bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-900 dark:border-amber-700 dark:bg-amber-950/50 dark:text-amber-200">
                  {minPurchaseBadge}
                </span>
              )}
            </p>
            {minPurchaseBadge && (
              <p className="mt-2 inline-flex items-center gap-1.5 rounded-xl border border-amber-200/80 bg-amber-50/70 px-3 py-1.5 text-xs text-amber-900 dark:border-amber-800/70 dark:bg-amber-950/40 dark:text-amber-200">
                <Info size={14} className="shrink-0" />
                <span>
                  Wholesale minimum purchase: <strong>{minPurchaseBadge}</strong> (mix any colours &amp; sizes of this product).
                </span>
              </p>
            )}
          </div>

          <div>
            <p className="mb-2 text-sm font-medium">Colour: {activeColor}</p>
            <div className="flex flex-wrap gap-2">
              {data.colors.map((swatch) => (
                <button
                  key={swatch.label}
                  type="button"
                  onClick={() => {
                    setColor(swatch.label);
                    setImageIndex(0);
                  }}
                  className={`flex items-center gap-2 rounded-full border px-3 py-1.5 text-sm ${
                    swatch.label === activeColor
                      ? "border-teal-700 bg-teal-50 font-semibold text-teal-900"
                      : "border-slate-200 bg-white hover:border-teal-300 dark:border-slate-700 dark:bg-slate-900"
                  }`}
                >
                  <span
                    className="h-4 w-4 rounded-full border border-slate-300"
                    style={{ backgroundColor: swatch.hex || undefined }}
                  />
                  {swatch.label}
                </button>
              ))}
            </div>
          </div>

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
            <table className="w-full text-center text-sm">
              <caption className="px-4 pt-3 text-left text-sm font-semibold">Stock by colour and size (pcs)</caption>
              <thead className="text-xs text-slate-500">
                <tr>
                  <th className="px-4 py-2 text-left">Colour</th>
                  {data.sizes.map((size) => (
                    <th key={size} className="px-3 py-2">
                      {size}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {data.colors.map((swatch) => (
                  <tr
                    key={swatch.label}
                    className={`border-t border-slate-100 dark:border-slate-800 ${swatch.label === activeColor ? "bg-teal-50/60 dark:bg-teal-900/20" : ""}`}
                  >
                    <td className="px-4 py-2 text-left font-medium">{swatch.label}</td>
                    {data.sizes.map((size) => {
                      const stock = data.stockMatrix[swatch.label]?.[size];
                      return (
                        <td
                          key={size}
                          className={`px-3 py-2 ${stock === undefined ? "text-slate-300" : stock === 0 ? "text-red-500" : "font-semibold text-emerald-700"}`}
                        >
                          {stock === undefined ? "-" : stock}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <p className="text-sm font-semibold">Select quantity - {activeColor}</p>
              <button
                type="button"
                onClick={addFullSet}
                disabled={isOwner || colorVariants.every((v) => v.available <= 0)}
                className="rounded-lg border border-teal-700 px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50 disabled:opacity-40"
              >
                +1 Full Set
              </button>
            </div>
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {colorVariants.map((variant) => {
                const value = qty[variant.id] || 0;
                return (
                  <div key={variant.id} className="flex items-center justify-between gap-3 py-2.5">
                    <div>
                      <p className="text-sm font-medium">Size {variant.sizeLabel}</p>
                      <p className="text-xs text-slate-500">
                        {formatInr(variant.price)} -{" "}
                        {variant.available > 0 ? t("common.pcs", { count: variant.available }) : t("common.soldOut")}
                      </p>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        aria-label={`Decrease ${variant.sizeLabel}`}
                        disabled={value <= 0}
                        onClick={() => setVariantQty(variant, value - 1)}
                        className="rounded-lg border p-1.5 disabled:opacity-30"
                      >
                        <Minus size={14} />
                      </button>
                      <input
                        type="number"
                        min={0}
                        max={variant.available}
                        value={value}
                        disabled={isOwner || variant.available <= 0}
                        onChange={(e) => setVariantQty(variant, Number(e.target.value) || 0)}
                        className="w-16 rounded-lg border px-2 py-1 text-center text-sm dark:border-slate-700 dark:bg-slate-900"
                      />
                      <button
                        type="button"
                        aria-label={`Increase ${variant.sizeLabel}`}
                        disabled={isOwner || value >= variant.available}
                        onClick={() => setVariantQty(variant, value + 1)}
                        className="rounded-lg border p-1.5 disabled:opacity-30"
                      >
                        <Plus size={14} />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {isOwner ? (
            <p className="rounded-xl bg-slate-100 px-4 py-3 text-sm text-slate-600">{t("wholesaleProduct.ownProduct")}</p>
          ) : (
            <div className="space-y-3 rounded-2xl border border-teal-200 bg-teal-50/60 p-4 dark:border-teal-900 dark:bg-teal-950/30">
              {lines.length > 0 && (
                <ul className="space-y-1 text-sm">
                  {lines.map(({ variant, quantity }) => (
                    <li key={variant.id} className="flex justify-between gap-3">
                      <span>
                        {variant.colorLabel} / {variant.sizeLabel} x {quantity}
                      </span>
                      <span className="font-medium">{formatInr(variant.price * quantity)}</span>
                    </li>
                  ))}
                </ul>
              )}
              <DeliveryAddressFields value={address} onChange={setAddress} />
              <label className="block space-y-1 text-sm">
                <span className="font-medium">Your mobile (shown to supplier)</span>
                <input
                  type="tel"
                  required
                  value={mobile}
                  onChange={(e) => setMobile(e.target.value)}
                  placeholder="10-digit mobile"
                  className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-teal-600 dark:border-slate-700 dark:bg-slate-900"
                />
              </label>
              {showCoupons && (
                <div className="space-y-2">
                  <div className="grid gap-2 sm:grid-cols-[1fr_auto]">
                    <label className="block space-y-1 text-sm sm:col-span-1">
                      <span className="font-medium">Store or referral reward coupon (optional)</span>
                      <input
                        value={couponCode}
                        onChange={(e) => setCouponCode(e.target.value.toUpperCase())}
                        placeholder="Store coupon or your RW- referral coupon"
                        className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm uppercase outline-none focus:border-teal-600 dark:border-slate-700 dark:bg-slate-900"
                      />
                    </label>
                    <button
                      type="button"
                      disabled={totalPcs === 0 || !meetsMinPurchase || previewBill.isPending}
                      onClick={() => previewBill.mutate()}
                      className="self-end rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 hover:bg-teal-50 disabled:opacity-50"
                    >
                      {previewBill.isPending ? "Checking…" : "Apply / preview bill"}
                    </button>
                  </div>
                  {((storeDiscounts || []).filter((d) => d.storeSlug === data.store.slug).length > 0 ||
                    (myRewardCoupons || []).length > 0) && (
                    <div className="flex flex-wrap gap-1.5">
                      {(storeDiscounts || [])
                        .filter((d) => d.storeSlug === data.store.slug)
                        .map((d) => (
                          <button
                            key={d.couponId}
                            type="button"
                            onClick={() => setCouponCode(d.code)}
                            className="rounded-full border border-amber-300 bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-900 hover:bg-amber-100"
                          >
                            Store: {d.code} ({d.discountType === "PERCENT" ? `${Number(d.discountValue)}%` : `₹${Number(d.discountValue)}`})
                          </button>
                        ))}
                      {(myRewardCoupons || []).map((rc) => (
                        <button
                          key={rc.code}
                          type="button"
                          onClick={() => setCouponCode(rc.code)}
                          className="rounded-full border border-teal-300 bg-teal-50 px-2.5 py-1 text-xs font-medium text-teal-900 hover:bg-teal-100"
                        >
                          ★ Reward: {rc.code} ({rc.discountType === "PERCENT" ? `${Number(rc.discountValue)}%` : `₹${Number(rc.discountValue)}`})
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              )}
              <textarea
                value={note}
                onChange={(e) => setNote(e.target.value)}
                rows={2}
                maxLength={1000}
                placeholder="Note for the supplier (optional)"
                className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-teal-600 dark:border-slate-700 dark:bg-slate-900"
              />
              {preview && (
                <div className="space-y-1 rounded-xl bg-white/80 px-3 py-2 text-sm dark:bg-slate-900/60">
                  <div className="flex justify-between"><span>Subtotal</span><span>{formatInr(preview.subtotal)}</span></div>
                  {preview.discountAmount > 0 && (
                    <div className="flex justify-between text-emerald-700">
                      <span>Discount{preview.couponCode ? ` (${preview.couponCode})` : ""}</span>
                      <span>-{formatInr(preview.discountAmount)}</span>
                    </div>
                  )}
                  <div className="flex justify-between"><span>Taxable</span><span>{formatInr(preview.taxableAmount)}</span></div>
                  <div className="flex justify-between"><span>CGST ({(preview.gstPercent / 2).toFixed(1)}%)</span><span>{formatInr(preview.cgstAmount)}</span></div>
                  <div className="flex justify-between"><span>SGST ({(preview.gstPercent / 2).toFixed(1)}%)</span><span>{formatInr(preview.sgstAmount)}</span></div>
                  <div className="flex justify-between border-t border-slate-200 pt-1 font-semibold dark:border-slate-700">
                    <span>Grand total</span>
                    <span>{formatInr(preview.grandTotal)}</span>
                  </div>
                </div>
              )}
              {minPurchaseBadge && (
                <div
                  className={`flex items-start gap-2 rounded-xl border px-3 py-2 text-xs ${
                    totalPcs > 0 && meetsMinPurchase
                      ? "border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-800/70 dark:bg-emerald-950/40 dark:text-emerald-200"
                      : "border-amber-200 bg-amber-50 text-amber-900 dark:border-amber-800/70 dark:bg-amber-950/40 dark:text-amber-200"
                  }`}
                >
                  {totalPcs > 0 && meetsMinPurchase ? (
                    <CheckCircle2 size={15} className="mt-0.5 shrink-0 text-emerald-600 dark:text-emerald-400" />
                  ) : (
                    <Info size={15} className="mt-0.5 shrink-0 text-amber-600 dark:text-amber-400" />
                  )}
                  <div className="space-y-0.5">
                    {totalPcs > 0 && meetsMinPurchase ? (
                      <p className="font-semibold">Minimum purchase criteria met ({minPurchaseBadge}). Ready to book!</p>
                    ) : (
                      <>
                        <p className="font-semibold">Minimum purchase required: {minPurchaseBadge}</p>
                        <p>
                          {[
                            missingQty > 0
                              ? `Add ${missingQty} more pc${missingQty === 1 ? "" : "s"} (${totalPcs}/${minOrderQty} pcs selected)`
                              : null,
                            missingAmount > 0
                              ? `Add ${formatInr(missingAmount)} more (${formatInr(totalAmount)}/${formatInr(minOrderAmount)})`
                              : null,
                          ]
                            .filter(Boolean)
                            .join(" · ")}
                        </p>
                      </>
                    )}
                  </div>
                </div>
              )}
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm">
                  <span className="font-semibold">{totalPcs}</span> pcs -{" "}
                  <span className="text-lg font-bold text-teal-800">
                    {formatInr(preview?.grandTotal ?? totalAmount)}
                  </span>
                </p>
                <button
                  type="button"
                  disabled={
                    totalPcs === 0 ||
                    !meetsMinPurchase ||
                    !mobile.trim() ||
                    !isDeliveryAddressReady(address) ||
                    place.isPending
                  }
                  onClick={() => place.mutate()}
                  className="rounded-xl bg-teal-700 px-6 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
                >
                  {place.isPending ? t("wholesaleProduct.placing") : t("wholesaleProduct.placeOrder")}
                </button>
              </div>
              {(place.isError || previewBill.isError) && (
                <p className="text-sm text-red-600">{apiErrorMessage(place.error || previewBill.error)}</p>
              )}
              <p className="text-xs text-slate-500">
                Stock is reserved when you book. Bill includes GST at the supplier store rate. Pay the supplier using their GSTIN on the order.
              </p>
            </div>
          )}
        </div>
      </div>

      {(data.description || data.details) && (
        <div className="grid gap-4 md:grid-cols-2">
          {data.description && (
            <section className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="mb-1 text-sm font-semibold">{t("common.description")}</h2>
              <p className="whitespace-pre-line text-sm text-slate-600 dark:text-slate-300">{data.description}</p>
            </section>
          )}
          {data.details && (
            <section className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="mb-1 text-sm font-semibold">Product details</h2>
              <p className="whitespace-pre-line text-sm text-slate-600 dark:text-slate-300">{data.details}</p>
            </section>
          )}
        </div>
      )}

      {(data.store.returnPolicyTitle ||
        data.store.returnPolicyDescription ||
        data.store.exchangePolicyTitle ||
        data.store.exchangePolicyDescription) && (
        <div className="grid gap-4 md:grid-cols-2">
          {(data.store.returnPolicyTitle || data.store.returnPolicyDescription) && (
            <section className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="mb-1 text-sm font-semibold">{data.store.returnPolicyTitle || "Return policy"}</h2>
              {data.store.returnPolicyDescription && (
                <p className="whitespace-pre-line text-sm text-slate-600 dark:text-slate-300">
                  {data.store.returnPolicyDescription}
                </p>
              )}
            </section>
          )}
          {(data.store.exchangePolicyTitle || data.store.exchangePolicyDescription) && (
            <section className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="mb-1 text-sm font-semibold">{data.store.exchangePolicyTitle || "Exchange policy"}</h2>
              {data.store.exchangePolicyDescription && (
                <p className="whitespace-pre-line text-sm text-slate-600 dark:text-slate-300">
                  {data.store.exchangePolicyDescription}
                </p>
              )}
            </section>
          )}
        </div>
      )}
    </div>
  );
}
