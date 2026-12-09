package com.catalogstudio.supplier.client;

import java.math.BigDecimal;

public interface PlatformCouponClient {

    CouponConfig fetchConfig();

    RewardCouponDiscount previewRewardCoupon(Long userId, String code, BigDecimal subtotal, String orderRef);

    RewardCouponDiscount redeemRewardCoupon(Long userId, String code, BigDecimal subtotal, String reference);

    record CouponConfig(
            boolean referralProgramEnabled,
            boolean signupCouponEnabled,
            boolean checkoutCouponsEnabled,
            boolean landingDiscountsEnabled
    ) {
        public static CouponConfig allEnabled() {
            return new CouponConfig(true, true, true, true);
        }
    }

    record RewardCouponDiscount(
            String code,
            String discountType,
            BigDecimal discountValue,
            BigDecimal discountAmount,
            String label
    ) {}
}
