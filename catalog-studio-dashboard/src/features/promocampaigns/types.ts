export type PromoChannel = "EMAIL" | "WHATSAPP" | "SMS";
export type AudienceBand = "500" | "100" | "1000" | "10000" | "100000" | "1000000" | "CUSTOM" | "MAX";
export type InterestMatchMode = "OR" | "AND";
export type RegistrationSort =
  | "ALL"
  | "ASCENDING"
  | "DESCENDING"
  | "MID_FROM_DATE"
  | "NEWEST_FIRST"
  | "OLDEST_FIRST";

export type ChannelCapability = {
  channel: PromoChannel;
  status: "READY" | string;
  note: string;
};

export type PromoQuote = {
  channels: PromoChannel[];
  audienceBand: AudienceBand;
  recurrenceCount: number;
  intervalClass: string;
  recipientCount: number;
  customVolumePriced: boolean;
  platformCostInr: number;
  profitInr: number;
  subtotalInr: number;
  platformFeeInr: number;
  profitPercent: number;
  platformFeePercent: number;
  gstRate: number;
  gstInr: number;
  payableInr: number;
  estimatedProviderCostInr: number;
  estimatedMarginInr: number;
  currency: string;
  rateCardVersion: string;
  pricingNote?: string;
  lines: Array<{
    channel: PromoChannel;
    platformCostInr: number;
    unitCostInr?: number;
    recipientCount?: number;
    estimatedProviderCostInr?: number;
    estimatedMarginInr?: number;
    rateFound: boolean;
    note?: string;
  }>;
  capabilities: ChannelCapability[];
};

export type PromoTestSendResult = {
  note: string;
  results: Array<{ channel: PromoChannel; sent: boolean; detail: string }>;
};

export type SmsTemplateShape = "CONTENT" | "LINK";

export type PromoCopySuggestion = {
  title: string;
  description: string;
  ctaText?: string | null;
};

export type PromoCopySuggestResult = {
  suggestions: PromoCopySuggestion[];
  source: string;
  note: string;
};

export type PromoSmsPreview = {
  compatible: boolean;
  shape: SmsTemplateShape | string;
  greetingUsed: string;
  finalSmsBody: string;
  templateId?: string | null;
  whitelistUrl: string;
  note: string;
  issues: string[];
};

export type InterestCategory = {
  id: number;
  uuid: string;
  code: string;
  name: string;
  sortOrder: number;
  children: InterestCategory[];
};

export type GeoState = {
  id: number;
  code: string;
  name: string;
  countryCode: string;
  sortOrder: number;
};

export type GeoCity = {
  id: number;
  name: string;
  stateId: number;
  stateCode: string;
  stateName: string;
  sortOrder: number;
};

export type MarketingConsent = {
  channel: PromoChannel;
  status: "OPTED_IN" | "OPTED_OUT" | "UNKNOWN";
  source: string;
  legalVersion?: string | null;
  grantedAt?: string | null;
  revokedAt?: string | null;
  updatedAt: string;
};

export type AudienceMode = "FILTER" | "SELECTED";

export type AudienceUserHit = {
  id: number;
  uuid: string;
  name: string;
  email: string;
  mobile?: string | null;
  role: string;
};

export type AudienceTargeting = {
  audienceBand: AudienceBand;
  recipientLimit?: number;
  accountTypes: string[];
  registeredFrom?: string;
  registeredTo?: string;
  registrationSort: RegistrationSort;
  midJoinDate?: string;
  states: string[];
  cities: string[];
  countries: string[];
  interestIds: number[];
  interestMatchMode: InterestMatchMode;
  channels: PromoChannel[];
  audienceMode?: AudienceMode;
  targetUserIds?: number[];
};

export type AudiencePreview = {
  requested: number;
  eligible: number;
  preferredMatched: number;
  randomFill: number;
  uniqueCount: number;
  exclusionsSummary: Record<string, number>;
  byInterest: Record<string, number>;
  note?: string;
  filters: AudienceTargeting;
};

export type PromoImage = {
  id: string;
  url: string;
  contentType?: string;
  originalName?: string;
  sortOrder: number;
};

export type PromoPayment = {
  id: string;
  orderId: string;
  paymentSessionId?: string | null;
  amountInr: number;
  status: string;
  expiresAt?: string | null;
  paidAt?: string | null;
  refundId?: string | null;
  refundAmountInr?: number | null;
  refundStatus?: string | null;
  refundedAt?: string | null;
};

export type PromoCampaignAnalytics = {
  totalCampaigns: number;
  draftCampaigns: number;
  pendingApproval: number;
  runningCampaigns: number;
  completedCampaigns: number;
  failedCampaigns: number;
  totalSpendInr: number;
  recipientsTargeted: number;
  recipientsSent: number;
  recipientsFailed: number;
  recipientsPartial: number;
  deliveryAccepted: number;
  deliveryFailed: number;
  campaignsByStatus: Record<string, number>;
  deliveriesByChannel: Record<string, number>;
};

export type PromoPaymentRow = {
  payment: PromoPayment;
  campaignId: string;
  campaignName?: string | null;
  campaignKind: string;
  campaignStatus: string;
};

export type PromoSchedule = {
  id: string;
  waveIndex: number;
  runAt: string;
  status: string;
  sentCount: number;
  failedCount: number;
};

export type PromoCampaign = {
  id: string;
  kind: string;
  description: string;
  name?: string | null;
  objective?: string | null;
  promotionalTitle?: string | null;
  shortDescription?: string | null;
  smsTemplateShape?: SmsTemplateShape | string | null;
  smsGreeting?: string | null;
  landingPageUrl?: string | null;
  ctaText?: string | null;
  timezone?: string | null;
  startAt?: string | null;
  endAt?: string | null;
  priority?: number | null;
  couponCode?: string | null;
  discountDetails?: string | null;
  recipientLimit?: number | null;
  registrationSort?: RegistrationSort | null;
  registeredFrom?: string | null;
  registeredTo?: string | null;
  midJoinDate?: string | null;
  interestMatchMode?: InterestMatchMode | null;
  accountTypes?: string[];
  states?: string[];
  cities?: string[];
  countries?: string[];
  interestIds?: number[];
  audienceMode?: AudienceMode;
  targetUserIds?: number[];
  channels: PromoChannel[];
  audienceBand: AudienceBand;
  recurrenceCount: number;
  intervalClass: string;
  status: string;
  platformCostInr?: number | null;
  profitInr?: number | null;
  platformFeeInr?: number | null;
  gstInr?: number | null;
  payableInr?: number | null;
  gstRate?: number | null;
  rateCardVersion?: string | null;
  quotedAt?: string | null;
  rejectReason?: string | null;
  reviewComment?: string | null;
  estimatedAudience?: number | null;
  audienceConfirmedAt?: string | null;
  submittedAt?: string | null;
  approvedAt?: string | null;
  paidAt?: string | null;
  createdAt: string;
  updatedAt: string;
  images: PromoImage[];
  payment?: PromoPayment | null;
  schedules: PromoSchedule[];
};

export type PromoUpsert = {
  kind: string;
  description: string;
  channels: PromoChannel[];
  audienceBand: AudienceBand;
  recurrenceCount: number;
  intervalClass: string;
  submit?: boolean;
  name?: string;
  objective?: string;
  promotionalTitle?: string;
  shortDescription?: string;
  smsTemplateShape?: SmsTemplateShape;
  smsGreeting?: string;
  landingPageUrl?: string;
  ctaText?: string;
  timezone?: string;
  startAt?: string;
  endAt?: string;
  couponCode?: string;
  discountDetails?: string;
  recipientLimit?: number;
  registrationSort?: RegistrationSort;
  registeredFrom?: string;
  registeredTo?: string;
  midJoinDate?: string;
  interestMatchMode?: InterestMatchMode;
  accountTypes?: string[];
  states?: string[];
  cities?: string[];
  countries?: string[];
  interestIds?: number[];
  audienceMode?: AudienceMode;
  targetUserIds?: number[];
};
