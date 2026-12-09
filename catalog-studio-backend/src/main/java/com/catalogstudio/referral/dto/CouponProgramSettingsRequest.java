package com.catalogstudio.referral.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CouponProgramSettingsRequest(
        boolean referralProgramEnabled,
        boolean signupCouponEnabled,
        boolean checkoutCouponsEnabled,
        boolean landingDiscountsEnabled,
        @NotBlank String referralRewardType,
        @NotNull @DecimalMin("0.01") BigDecimal referralRewardValue,
        @DecimalMin("0.00") BigDecimal referralMaxDiscount,
        Integer referralExpiryDays
) {}
