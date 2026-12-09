package com.catalogstudio.referral.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CouponProgramSettingsResponse(
        boolean referralProgramEnabled,
        boolean signupCouponEnabled,
        boolean checkoutCouponsEnabled,
        boolean landingDiscountsEnabled,
        String referralRewardType,
        BigDecimal referralRewardValue,
        BigDecimal referralMaxDiscount,
        Integer referralExpiryDays,
        Instant updatedAt
) {}
