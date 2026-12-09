export type CouponProgramConfig = {
  referralProgramEnabled: boolean;
  signupCouponEnabled: boolean;
  checkoutCouponsEnabled: boolean;
  landingDiscountsEnabled: boolean;
  referralRewardType: "PERCENT" | "FIXED";
  referralRewardValue: number;
  referralMaxDiscount?: number | null;
  referralExpiryDays?: number | null;
  updatedAt?: string;
};

export type RewardCoupon = {
  id: string;
  code: string;
  discountType: "PERCENT" | "FIXED";
  discountValue: number;
  maxDiscount?: number | null;
  status: "ACTIVE" | "RESERVED" | "USED" | "EXPIRED" | "REVOKED";
  usedPaymentType?: string | null;
  usedReference?: string | null;
  discountApplied?: number | null;
  usedAt?: string | null;
  expiresAt?: string | null;
  createdAt: string;
};

export type ReferralHistoryItem = {
  id: string;
  referredEmailMasked: string;
  status: "PENDING_VERIFICATION" | "REWARDED";
  createdAt: string;
  rewardedAt?: string | null;
};

export type MyReferralSummary = {
  referralProgramEnabled: boolean;
  signupCouponEnabled: boolean;
  checkoutCouponsEnabled: boolean;
  referralCode: string;
  sharePath: string;
  rewardType: "PERCENT" | "FIXED";
  rewardValue: number;
  maxDiscount?: number | null;
  expiryDays?: number | null;
  totalReferrals: number;
  rewardedReferrals: number;
  activeCouponsCount: number;
  rewardCoupons: RewardCoupon[];
  referrals: ReferralHistoryItem[];
};

export type PublicStoreDiscount = {
  couponId: string;
  storeId: string;
  storeName: string;
  storeSlug: string;
  code: string;
  discountType: "PERCENT" | "FIXED";
  discountValue: number;
  minOrder?: number | null;
  maxDiscount?: number | null;
  oneTimePerBuyer: boolean;
  endsAt?: string | null;
};

export type AdminStoreCoupon = {
  id: string;
  storeId?: string | null;
  storeName: string;
  storeSlug?: string | null;
  code: string;
  discountType: "PERCENT" | "FIXED";
  discountValue: number;
  minOrder?: number | null;
  maxDiscount?: number | null;
  usageLimit?: number | null;
  usedCount: number;
  active: boolean;
  oneTimePerBuyer: boolean;
  approvalStatus: "PENDING_APPROVAL" | "APPROVED" | "REJECTED";
  rejectionReason?: string | null;
  reviewedAt?: string | null;
  startsAt?: string | null;
  endsAt?: string | null;
  createdAt: string;
};
