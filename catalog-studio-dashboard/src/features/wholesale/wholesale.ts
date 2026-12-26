import type { SubscriptionStatus } from "../../types";

export type WholesaleCategory = { id: string; name: string; slug: string; productCount: number };

/** AI suggestions from POST /wholesale/supplier/products/autofill */
export type ProductAutofill = {
  title?: string | null;
  description?: string | null;
  details?: string | null;
  categoryId?: string | null;
  categoryName?: string | null;
  primaryColor?: string | null;
  colorHex?: string | null;
  productType?: string | null;
  overallConfidence?: number | null;
};

export type PageResult<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
};

export type ColorSwatch = { label: string; hex?: string | null };

export type ProductCard = {
  id: string;
  slug: string;
  title: string;
  code: string;
  status: string;
  primaryImageUrl?: string | null;
  minPrice?: number | null;
  maxPrice?: number | null;
  mrp?: number | null;
  minOrderQty?: number | null;
  minOrderAmount?: number | null;
  colors: ColorSwatch[];
  totalStock: number;
  bookedCount: number;
  categoryName?: string | null;
  categorySlug?: string | null;
  storeId?: string | null;
  storeName?: string | null;
  storeSlug?: string | null;
};

export type VariantCell = {
  id: string;
  sku: string;
  colorLabel: string;
  sizeLabel: string;
  colorHex?: string | null;
  price: number;
  mrp?: number | null;
  available: number;
  onHand?: number | null;
  reserved?: number | null;
  status: string;
};

export type ProductDetail = {
  id: string;
  slug: string;
  title: string;
  code: string;
  status: string;
  description?: string | null;
  details?: string | null;
  mrp?: number | null;
  minOrderQty?: number | null;
  minOrderAmount?: number | null;
  minPrice?: number | null;
  maxPrice?: number | null;
  totalStock: number;
  bookedCount: number;
  category: WholesaleCategory;
  store: {
    id: string;
    name: string;
    slug: string;
    city?: string | null;
    state?: string | null;
    phone?: string | null;
    email?: string | null;
    returnPolicyTitle?: string | null;
    returnPolicyDescription?: string | null;
    exchangePolicyTitle?: string | null;
    exchangePolicyDescription?: string | null;
  };
  images: { id: string; url: string; colorLabel?: string | null; sortOrder: number }[];
  colors: ColorSwatch[];
  sizes: string[];
  stockMatrix: Record<string, Record<string, number>>;
  variants: VariantCell[];
};

export type BankDetails = {
  accountName?: string | null;
  accountNumber?: string | null;
  bankName?: string | null;
  ifsc?: string | null;
  branch?: string | null;
  masked?: boolean;
};

export type OrderLogistics = {
  courierName?: string | null;
  trackingNumber?: string | null;
  trackingUrl?: string | null;
  at?: string | null;
};

export type OrderTimelineItem = {
  id: string;
  fromStatus?: string | null;
  toStatus: string;
  actorRole?: string | null;
  note?: string | null;
  at: string;
};

export type WholesaleOrderStatus =
  | "PLACED"
  | "ACCEPTED"
  | "REJECTED"
  | "CANCELLED"
  | "PAYMENT_SUBMITTED"
  | "READY_FOR_DISPATCH"
  | "DISPATCHED"
  | "RETURN_REQUESTED"
  | "RETURN_IN_TRANSIT"
  | "RETURN_RECEIVED"
  | "PRODUCT_CHECKING"
  | "REFUND_INITIATED"
  | "REFUNDED"
  | "EXCHANGE_REQUESTED"
  | "EXCHANGE_IN_TRANSIT"
  | "EXCHANGE_RECEIVED"
  | "EXCHANGE_CHECKING"
  | "EXCHANGE_ACCEPTED"
  | "EXCHANGE_READY_TO_SHIP"
  | "EXCHANGE_DISPATCHED"
  | "FULFILLED";

export type WholesaleStore = {
  id: string;
  storeName: string;
  slug: string;
  description?: string | null;
  city?: string | null;
  state?: string | null;
  addressLine?: string | null;
  pincode?: string | null;
  pan?: string | null;
  status: string;
  productCount: number;
  categories: WholesaleCategory[];
  gstin?: string | null;
  gstLegalName?: string | null;
  gstVerificationStatus?: string | null;
  gstVerifiedAt?: string | null;
  phone?: string | null;
  email?: string | null;
  gstPercent?: number | null;
  bankAccountName?: string | null;
  bankAccountNumber?: string | null;
  bankName?: string | null;
  bankIfsc?: string | null;
  bankBranch?: string | null;
  invoiceTerms?: string | null;
  returnPolicyTitle?: string | null;
  returnPolicyDescription?: string | null;
  exchangePolicyTitle?: string | null;
  exchangePolicyDescription?: string | null;
  deletionRequestedAt?: string | null;
  deletionVisibleUntil?: string | null;
  purgeAfter?: string | null;
  readOnly?: boolean | null;
  deletionRevocable?: boolean | null;
  dataHidden?: boolean | null;
  memberRole?: string | null;
  permissions?: string[] | null;
};

export type StoreMember = {
  id: string;
  userId: number;
  email?: string | null;
  name?: string | null;
  role: string;
  status: string;
  invitedAt?: string | null;
  activatedAt?: string | null;
};

export type WholesaleCoupon = {
  id: string;
  code: string;
  discountType: "PERCENT" | "FIXED";
  discountValue: number;
  minOrder?: number | null;
  maxDiscount?: number | null;
  startsAt?: string | null;
  endsAt?: string | null;
  usageLimit?: number | null;
  usedCount: number;
  active: boolean;
  oneTimePerBuyer?: boolean;
  approvalStatus?: "PENDING_APPROVAL" | "APPROVED" | "REJECTED";
  rejectionReason?: string | null;
  reviewedAt?: string | null;
};

export type OrderBillPreview = {
  subtotal: number;
  discountAmount: number;
  taxableAmount: number;
  cgstAmount: number;
  sgstAmount: number;
  gstPercent: number;
  grandTotal: number;
  couponCode?: string | null;
};

export type OrderItem = {
  id: string;
  variantId?: string | null;
  productId?: string | null;
  productTitle: string;
  colorLabel?: string | null;
  sizeLabel?: string | null;
  sku?: string | null;
  hsnSac?: string | null;
  unitPrice: number;
  acceptedUnitPrice?: number | null;
  quantity: number;
  lineTotal: number;
};

export type WholesaleOrder = {
  id: string;
  orderNumber: string;
  status: WholesaleOrderStatus;
  source?: "ONLINE" | "MANUAL" | null;
  buyerNote?: string | null;
  supplierNote?: string | null;
  subtotal: number;
  discountAmount?: number | null;
  taxableAmount?: number | null;
  cgstAmount?: number | null;
  sgstAmount?: number | null;
  gstPercent?: number | null;
  grandTotal?: number | null;
  couponCode?: string | null;
  buyerName?: string | null;
  buyerEmail?: string | null;
  buyerMobile?: string | null;
  buyerGstin?: string | null;
  buyerAddress?: string | null;
  acceptedTotal?: number | null;
  currency: string;
  placedAt: string;
  acceptedAt?: string | null;
  rejectedAt?: string | null;
  estimatedDispatchAt?: string | null;
  paymentConfirmationNote?: string | null;
  paymentReceiptUrl?: string | null;
  paymentSubmittedAt?: string | null;
  outboundShipment?: OrderLogistics | null;
  returnType?: "RETURN" | "EXCHANGE" | "CANCEL" | string | null;
  returnReason?: string | null;
  returnShipment?: OrderLogistics | null;
  productCheckResult?: "PASSED" | "FAILED" | string | null;
  productCheckNote?: string | null;
  productCheckedAt?: string | null;
  refundInitiatedAt?: string | null;
  refundedAt?: string | null;
  refundNote?: string | null;
  refundBank?: BankDetails | null;
  exchangeShipment?: OrderLogistics | null;
  billPdfUrl?: string | null;
  storeId?: string | null;
  storeName?: string | null;
  items: OrderItem[];
  supplierContact?: { phone?: string | null; email?: string | null } | null;
  supplierBank?: BankDetails | null;
  buyer?: {
    name?: string | null;
    email?: string | null;
    mobile?: string | null;
    gstin?: string | null;
    address?: string | null;
  } | null;
  timeline?: OrderTimelineItem[] | null;
};

export function formatInr(value?: number | null) {
  if (value === null || value === undefined) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: value % 1 === 0 ? 0 : 2,
  }).format(value);
}

export function priceRange(min?: number | null, max?: number | null) {
  if (min === null || min === undefined) return "-";
  if (max === null || max === undefined || max === min) return formatInr(min);
  return `${formatInr(min)} - ${formatInr(max)}`;
}

export function formatMinPurchase(minQty?: number | null, minAmount?: number | null): string | null {
  const parts: string[] = [];
  if (minQty && minQty > 1) parts.push(`Min ${minQty} pcs`);
  if (minAmount && minAmount > 0) parts.push(`Min ${formatInr(minAmount)}`);
  return parts.length > 0 ? parts.join(" · ") : null;
}

/** Same rule as the backend: plan SUPPLIER or features.wholesaleSupplier = true. */
export function canSupply(access?: Pick<SubscriptionStatus, "plan" | "features" | "accessEntitled"> | null) {
  if (!access) return false;
  const plan = String(access.plan || "").toUpperCase();
  if (plan === "SUPPLIER" || plan.startsWith("SUPPLIER_")) return true;
  const flag = access.features?.wholesaleSupplier;
  return flag === true || flag === "true";
}

/** Backend also allows staff; UI mirrors that for Create store CTAs. */
export function canOpenSupplierStore(
  access?: Pick<SubscriptionStatus, "plan" | "features" | "accessEntitled"> | null,
  role?: string | null,
) {
  if (role === "ADMIN" || role === "SUPERADMIN") return true;
  return canSupply(access);
}

/** Owner plan or store seat (team member). */
export function canAccessSupplierWorkspace(
  access?: Pick<SubscriptionStatus, "plan" | "features" | "accessEntitled"> | null,
  role?: string | null,
  store?: Pick<WholesaleStore, "memberRole"> | null,
) {
  if (role === "ADMIN" || role === "SUPERADMIN") return true;
  if (canSupply(access)) return true;
  return Boolean(store?.memberRole);
}

/** Seat-only users should not see buyer Live Stock / My bookings menus. */
export function isStoreSeatOnly(
  access?: Pick<SubscriptionStatus, "plan" | "features" | "accessEntitled"> | null,
  store?: Pick<WholesaleStore, "memberRole"> | null,
  accountRole?: string | null,
) {
  const ownSupplierPlan = Boolean(canSupply(access) && access?.accessEntitled);
  if (accountRole === "TEAM_MEMBER" && !ownSupplierPlan) return true;
  const role = store?.memberRole;
  if (!role || role === "OWNER" || ownSupplierPlan) return false;
  // Existing entitled sellers invited onto a store keep their own seller workspace.
  if (access?.accessEntitled) return false;
  return true;
}

export function isStoreSeatMember(store?: Pick<WholesaleStore, "memberRole"> | null) {
  return Boolean(store?.memberRole && store.memberRole !== "OWNER");
}

export function storeHasPermission(
  store: Pick<WholesaleStore, "permissions" | "memberRole"> | null | undefined,
  permission: string,
) {
  if (!store) return false;
  if (store.memberRole === "OWNER" || store.permissions == null) return true;
  return store.permissions.includes(permission);
}

const STORE_SEAT_SESSION_KEY = "cs_store_seat";

/** Remember seat-only sessions so a 402 from seller APIs does not bounce staff to Subscription. */
export function markStoreSeatSession(seatOnly: boolean) {
  try {
    if (seatOnly) sessionStorage.setItem(STORE_SEAT_SESSION_KEY, "1");
    else sessionStorage.removeItem(STORE_SEAT_SESSION_KEY);
  } catch {
    /* ignore private-mode storage failures */
  }
}

export function isStoreSeatSession() {
  try {
    return sessionStorage.getItem(STORE_SEAT_SESSION_KEY) === "1";
  } catch {
    return false;
  }
}

export function storeSeatRoleLabel(role?: string | null) {
  if (role === "MANAGER") return "Store manager";
  if (role === "BILLING") return "Billing clerk";
  if (role === "INVENTORY") return "Inventory clerk";
  if (role === "OWNER") return "Store owner";
  return "Store team";
}

export const ORDER_STATUS_STYLE: Record<string, string> = {
  PLACED: "bg-amber-100 text-amber-800",
  ACCEPTED: "bg-teal-100 text-teal-800",
  PAYMENT_SUBMITTED: "bg-sky-100 text-sky-800",
  READY_FOR_DISPATCH: "bg-indigo-100 text-indigo-800",
  DISPATCHED: "bg-blue-100 text-blue-800",
  FULFILLED: "bg-emerald-100 text-emerald-800",
  REJECTED: "bg-red-100 text-red-700",
  CANCELLED: "bg-slate-200 text-slate-700",
  RETURN_REQUESTED: "bg-orange-100 text-orange-800",
  RETURN_IN_TRANSIT: "bg-orange-100 text-orange-800",
  RETURN_RECEIVED: "bg-orange-100 text-orange-900",
  PRODUCT_CHECKING: "bg-violet-100 text-violet-800",
  REFUND_INITIATED: "bg-fuchsia-100 text-fuchsia-800",
  REFUNDED: "bg-emerald-100 text-emerald-900",
  EXCHANGE_REQUESTED: "bg-cyan-100 text-cyan-800",
  EXCHANGE_IN_TRANSIT: "bg-cyan-100 text-cyan-800",
  EXCHANGE_RECEIVED: "bg-cyan-100 text-cyan-900",
  EXCHANGE_CHECKING: "bg-violet-100 text-violet-800",
  EXCHANGE_ACCEPTED: "bg-teal-100 text-teal-900",
  EXCHANGE_READY_TO_SHIP: "bg-indigo-100 text-indigo-900",
  EXCHANGE_DISPATCHED: "bg-blue-100 text-blue-900",
};

export function canBuyerCancel(status: string) {
  return ["PLACED", "ACCEPTED", "PAYMENT_SUBMITTED", "READY_FOR_DISPATCH"].includes(status);
}

export function canBuyerPay(status: string) {
  return status === "ACCEPTED";
}

export function canBuyerRequestReturn(status: string) {
  return status === "DISPATCHED" || status === "EXCHANGE_DISPATCHED" || status === "FULFILLED";
}

export function formatDateTime(value?: string | null) {
  if (!value) return "";
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? ""
    : date.toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" });
}

/** Fetch bill PDF as a blob (shared by download + print). */
export async function fetchBillPdfBlob(url: string) {
  const headers: Record<string, string> = {};
  if (url.includes("/wholesale/") && url.includes("/bill.pdf")) {
    const token = localStorage.getItem("cs_access");
    if (token) headers.Authorization = `Bearer ${token}`;
  }
  const response = await fetch(url, { credentials: "omit", cache: "no-store", headers });
  if (!response.ok) {
    throw new Error(response.status === 423 ? "Enter the store bill key to open this PDF" : "Could not load bill PDF");
  }
  return response.blob();
}

/** Fetch bill PDF as a blob and trigger a real file download (avoids PWA/SPA navigation). */
export async function downloadBillPdf(url: string, orderNumber?: string | null) {
  const blob = await fetchBillPdfBlob(url);
  const objectUrl = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = objectUrl;
  anchor.download = `${(orderNumber || "invoice").replace(/[^\w.-]+/g, "_")}.pdf`;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(objectUrl);
}
