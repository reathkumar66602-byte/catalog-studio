package com.catalogstudio.referral.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MyReferralSummaryResponse(
        boolean referralProgramEnabled,
        boolean signupCouponEnabled,
        boolean checkoutCouponsEnabled,
        String referralCode,
        String sharePath,
        String rewardType,
        BigDecimal rewardValue,
        BigDecimal maxDiscount,
        Integer expiryDays,
        int totalReferrals,
        int rewardedReferrals,
        int activeCouponsCount,
        List<RewardCouponResponse> rewardCoupons,
        List<ReferralHistoryItem> referrals
) {
    public record ReferralHistoryItem(
            UUID id,
            String referredEmailMasked,
            String status,
            Instant createdAt,
            Instant rewardedAt
    ) {}
}
