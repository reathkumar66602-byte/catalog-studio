package com.catalogstudio.referral.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.referral.dto.CouponProgramSettingsRequest;
import com.catalogstudio.referral.dto.CouponProgramSettingsResponse;
import com.catalogstudio.referral.entity.CouponProgramSettings;
import com.catalogstudio.referral.repository.CouponProgramSettingsRepository;
import java.math.BigDecimal;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CouponSettingsService {

    private static final String DEFAULT_KEY = "default";

    private final CouponProgramSettingsRepository repository;

    @Transactional
    public CouponProgramSettings current() {
        return repository.findBySettingsKey(DEFAULT_KEY).orElseGet(() -> repository.save(
                CouponProgramSettings.builder()
                        .settingsKey(DEFAULT_KEY)
                        .referralProgramEnabled(true)
                        .signupCouponEnabled(true)
                        .checkoutCouponsEnabled(true)
                        .landingDiscountsEnabled(true)
                        .referralRewardType("PERCENT")
                        .referralRewardValue(new BigDecimal("50.00"))
                        .referralMaxDiscount(new BigDecimal("2000.00"))
                        .build()));
    }

    @Transactional
    public CouponProgramSettingsResponse view() {
        return toView(current());
    }

    @Transactional
    public CouponProgramSettingsResponse update(CouponProgramSettingsRequest request, Long actorUserId) {
        String type = request.referralRewardType() == null
                ? ""
                : request.referralRewardType().trim().toUpperCase(Locale.ROOT);
        if (!"PERCENT".equals(type) && !"FIXED".equals(type)) {
            throw ApiException.badRequest("Referral reward type must be PERCENT or FIXED");
        }
        if ("PERCENT".equals(type) && request.referralRewardValue().compareTo(new BigDecimal("100")) > 0) {
            throw ApiException.badRequest("Percent discount cannot exceed 100");
        }
        if (request.referralExpiryDays() != null && request.referralExpiryDays() <= 0) {
            throw ApiException.badRequest("Expiry days must be greater than 0");
        }
        CouponProgramSettings settings = current();
        settings.setReferralProgramEnabled(request.referralProgramEnabled());
        settings.setSignupCouponEnabled(request.signupCouponEnabled());
        settings.setCheckoutCouponsEnabled(request.checkoutCouponsEnabled());
        settings.setLandingDiscountsEnabled(request.landingDiscountsEnabled());
        settings.setReferralRewardType(type);
        settings.setReferralRewardValue(request.referralRewardValue());
        settings.setReferralMaxDiscount(request.referralMaxDiscount());
        settings.setReferralExpiryDays(request.referralExpiryDays());
        settings.setUpdatedByUserId(actorUserId);
        return toView(repository.save(settings));
    }

    private CouponProgramSettingsResponse toView(CouponProgramSettings s) {
        return new CouponProgramSettingsResponse(
                s.isReferralProgramEnabled(),
                s.isSignupCouponEnabled(),
                s.isCheckoutCouponsEnabled(),
                s.isLandingDiscountsEnabled(),
                s.getReferralRewardType(),
                s.getReferralRewardValue(),
                s.getReferralMaxDiscount(),
                s.getReferralExpiryDays(),
                s.getUpdatedAt()
        );
    }
}
