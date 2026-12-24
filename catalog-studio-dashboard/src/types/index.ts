export type ApiResponse<T> = {
  success: boolean;
  message: string;
  data: T;
  errors?: { field: string; message: string }[];
  traceId?: string;
};

export type UserSummary = {
  id: string;
  name: string;
  email: string;
  role: string;
  emailVerified: boolean;
  mobile?: string;
  mobileVerified?: boolean;
  businessName?: string;
  plan?: string;
  planStatus?: string;
  accessEntitled?: boolean;
  requiresRecharge?: boolean;
  trialEndsOn?: string;
  daysRemaining?: number;
  preferredLocale?: string;
  enabledFeatures?: string[];
};

export type AuthPayload = {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
};

export type AuthFlow = {
  otpRequired: boolean;
  challengeId?: string;
  maskedEmail?: string;
  otpExpiresInSeconds?: number;
  resendAfterSeconds?: number;
  purpose?: string;
  session?: AuthPayload;
  channel?: string;
  maskedDestination?: string;
  deliveryNote?: string;
};

export type Product = {
  id: string;
  name: string;
  productType?: string;
  category?: string;
  subcategory?: string;
  gender?: string;
  ageGroup?: string;
  primaryColor?: string;
  pattern?: string;
  material?: string;
  sleeveType?: string;
  neckType?: string;
  collarType?: string;
  fit?: string;
  occasion?: string;
  style?: string;
  description?: string;
  status: string;
  createdAt: string;
  updatedAt: string;
  images: { id?: string; url: string; order: number; primary: boolean }[];
  attributes?: { name: string; value: string; confidence?: number; source: string }[];
  titles?: { id: string; title: string; selected: boolean; source: string }[];
};

export type AnalysisResult = {
  analysisId: string;
  productId: string;
  status: string;
  provider: string;
  model: string;
  overallConfidence?: number;
  createdAt: string;
  product: {
    productType?: string;
    category?: string;
    subCategory?: string;
    gender?: string;
    ageGroup?: string;
    primaryColor?: string;
    secondaryColors?: string[];
    colorConfidence?: number;
    pattern?: string;
    patternConfidence?: number;
    material?: string;
    materialConfidence?: number;
    sleeveType?: string;
    neckType?: string;
    collarType?: string;
    fit?: string;
    occasion?: string;
    style?: string;
    productDescription?: string;
    suggestedTitles?: string[];
    suggestedDescriptions?: string[];
    keywords?: string[];
    overallConfidence?: number;
    uncertainFields?: string[];
    images?: { id: string; url: string; order: number; primary: boolean }[];
  };
};

export type PlanCard = {
  id: string;
  name: string;
  price: number;
  billingCycle: string;
  features: Record<string, unknown>;
  status: string;
  purchasable: boolean;
};

export type SubscriptionStatus = {
  plan: string;
  status: string;
  effectiveStatus: string;
  startDate: string;
  endDate: string;
  accessEntitled: boolean;
  requiresRecharge: boolean;
  /** True when signup had no trial (trialDays=0) and the seller has not unlocked a plan yet. */
  awaitingFirstPlan?: boolean;
  trialActive: boolean;
  daysRemaining: number;
  features: Record<string, unknown>;
  registeredEmail: string;
  trialDaysConfigured: number;
  rechargeHeadline: string;
  rechargeBody: string;
  pendingPlan?: string | null;
  /** True after expiry when the seller can still view and download records. */
  accessReadable?: boolean;
  paymentNotice?: {
    paymentProvider?: string;
    whatsappNumber: string;
    upiId: string;
    payeeName: string;
    qrImageUrl?: string | null;
    instructions: string;
  };
};

export type PaymentCheckout = {
  provider: string;
  checkoutUrl: string;
  sessionId: string;
  paymentSessionId?: string | null;
  plan: string;
  amount: number;
  billingCycle: string;
  registeredEmail: string;
  upiId?: string | null;
  payeeName?: string | null;
  qrImageUrl?: string | null;
  qrImageDataUrl?: string | null;
  whatsappNumber?: string | null;
  whatsappUrl?: string | null;
  whatsappMessage?: string | null;
  notice: string;
  instructions: string;
  pricing?: PriceBreakdown;
};

export type PriceBreakdown = {
  baseAmount: number;
  discountAmount: number;
  serviceCharge: number;
  gstAmount: number;
  totalAmount: number;
  serviceChargePercent: number;
  gstPercent: number;
  promoCode?: string | null;
  discountLabel?: string | null;
  companyLegalName?: string | null;
  companyGstin?: string | null;
  parentCompanyName?: string | null;
};

export type BillingPromoOption = {
  id: string;
  code: string;
  description?: string;
  discountType: string;
  discountValue: number;
  status?: string;
  maxUses?: number | null;
  usedCount?: number;
};

export type BillingSettings = {
  trialDays: number;
  trialPlan: string;
  whatsappNumber: string;
  whatsappMessageTemplate: string;
  upiId: string;
  payeeName: string;
  qrImageUrl?: string | null;
  paymentProvider?: string;
  paymentInstructions: string;
  rechargeHeadline: string;
  rechargeBody: string;
  companyLegalName?: string;
  companyGstin?: string;
  parentCompanyName?: string;
  serviceChargePercent?: number;
  gstPercent?: number;
  storeStaffAddonPriceInr?: number;
  storeStaffAddonSeats?: number;
};

export type AccountProfile = {
  name?: string;
  username?: string;
  email?: string;
  mobile?: string;
  mobileVerified?: boolean;
  role?: string;
  businessName?: string;
  gstNumber?: string;
  address?: string;
  preferredAiProvider?: string;
  preferredLocale?: string;
  plan?: string;
  planStatus?: string;
  emailVerified?: boolean;
  accessEntitled?: boolean;
  requiresRecharge?: boolean;
  enabledFeatures?: string[];
};

export type UserSessionRow = {
  id: string;
  deviceName?: string;
  ipAddress?: string;
  lastUsedAt?: string;
};

export type TransactionRow = {
  id: string;
  createdAt?: string;
  plan?: string;
  type?: string;
  status?: string;
  amount?: number;
  currency?: string;
  provider?: string;
  reference?: string;
  baseAmount?: number;
  serviceCharge?: number;
  gstAmount?: number;
  discountAmount?: number;
  promoCode?: string;
  companyGstin?: string;
  invoiceNumber?: string;
  billAvailable?: boolean;
};


