package com.catalogstudio.referral.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.referral.dto.MyReferralSummaryResponse;
import com.catalogstudio.referral.dto.MyReferralSummaryResponse.ReferralHistoryItem;
import com.catalogstudio.referral.dto.ReferralLookupResponse;
import com.catalogstudio.referral.dto.RewardCouponResponse;
import com.catalogstudio.referral.entity.CouponProgramSettings;
import com.catalogstudio.referral.entity.Referral;
import com.catalogstudio.referral.entity.ReferralCode;
import com.catalogstudio.referral.entity.UserRewardCoupon;
import com.catalogstudio.referral.repository.ReferralCodeRepository;
import com.catalogstudio.referral.repository.ReferralRepository;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ReferralCodeRepository referralCodeRepository;
    private final ReferralRepository referralRepository;
    private final UserRepository userRepository;
    private final CouponSettingsService settingsService;
    private final RewardCouponService rewardCouponService;

    @Transactional(readOnly = true)
    public ReferralLookupResponse lookup(String code) {
        CouponProgramSettings settings = settingsService.current();
        if (!settings.isReferralProgramEnabled() || !settings.isSignupCouponEnabled()) {
            return new ReferralLookupResponse(code, false, null, BigDecimal.ZERO, 0, "Referral codes are currently disabled");
        }
        return referralCodeRepository.findByCodeIgnoreCase(code.trim())
                .filter(ReferralCode::isActive)
                .map(ref -> new ReferralLookupResponse(
                        ref.getCode(),
                        true,
                        settings.getReferralRewardType(),
                        settings.getReferralRewardValue(),
                        ref.getTrialDays(),
                        ref.getUser() != null
                                ? "Valid referral code — referrer earns a 1-time discount coupon after you verify your account"
                                : ref.getDescription()
                ))
                .orElse(new ReferralLookupResponse(code, false, null, BigDecimal.ZERO, 0, "Invalid referral code"));
    }

    @Transactional
    public ReferralCode getOrCreatePersonalCode(User user) {
        return referralCodeRepository.findFirstByUser_IdOrderByCreatedAtAsc(user.getId())
                .orElseGet(() -> {
                    String code = generatePersonalCode(user);
                    return referralCodeRepository.save(ReferralCode.builder()
                            .user(user)
                            .code(code)
                            .discountType("PERCENT")
                            .discountValue(settingsService.current().getReferralRewardValue())
                            .trialDays(0)
                            .description("Personal referral code for " + user.getEmail())
                            .status("ACTIVE")
                            .build());
                });
    }

    @Transactional
    public MyReferralSummaryResponse mySummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
        CouponProgramSettings settings = settingsService.current();
        ReferralCode personal = getOrCreatePersonalCode(user);
        List<RewardCouponResponse> coupons = rewardCouponService.listForUser(userId);
        List<Referral> referrals = referralRepository.findByReferrer_IdOrderByCreatedAtDesc(userId);

        int rewardedCount = (int) referrals.stream()
                .filter(r -> "REWARDED".equals(r.getStatus()))
                .count();
        int activeCouponsCount = (int) coupons.stream()
                .filter(c -> "ACTIVE".equals(c.status()))
                .count();

        List<ReferralHistoryItem> history = referrals.stream()
                .map(r -> new ReferralHistoryItem(
                        r.getUuid(),
                        maskEmail(r.getReferred() == null ? null : r.getReferred().getEmail()),
                        r.getStatus(),
                        r.getCreatedAt(),
                        r.getRewardedAt()
                ))
                .toList();

        return new MyReferralSummaryResponse(
                settings.isReferralProgramEnabled(),
                settings.isSignupCouponEnabled(),
                settings.isCheckoutCouponsEnabled(),
                personal.getCode(),
                "/register?ref=" + personal.getCode(),
                settings.getReferralRewardType(),
                settings.getReferralRewardValue(),
                settings.getReferralMaxDiscount(),
                settings.getReferralExpiryDays(),
                referrals.size(),
                rewardedCount,
                activeCouponsCount,
                coupons,
                history
        );
    }

    /**
     * Records a referral during signup. Returns extra trial days (if any) for legacy static codes.
     */
    @Transactional
    public Integer recordSignupReferral(User referredUser, String rawCode, boolean verifiedNow) {
        if (!StringUtils.hasText(rawCode)) {
            return null;
        }
        CouponProgramSettings settings = settingsService.current();
        if (!settings.isReferralProgramEnabled() || !settings.isSignupCouponEnabled()) {
            throw ApiException.badRequest("Referral signup codes are currently disabled");
        }
        ReferralCode code = referralCodeRepository.findByCodeIgnoreCase(rawCode.trim())
                .filter(ReferralCode::isActive)
                .orElseThrow(() -> ApiException.badRequest("Referral code is invalid or expired"));

        if (code.getUser() != null && code.getUser().getId().equals(referredUser.getId())) {
            throw ApiException.badRequest("You cannot use your own referral code");
        }
        if (referralRepository.existsByReferredId(referredUser.getId())) {
            return code.getTrialDays() > 0 ? code.getTrialDays() : null;
        }

        Referral referral = referralRepository.save(Referral.builder()
                .referrer(code.getUser())
                .referred(referredUser)
                .referralCode(code.getCode())
                .status("PENDING_VERIFICATION")
                .build());

        if (verifiedNow) {
            unlockRewardForReferral(referral, settings);
        }
        return code.getTrialDays() > 0 ? code.getTrialDays() : null;
    }

    /**
     * Unlocks the referrer's 1-time reward coupon once the referred user verifies their account (OTP / Google).
     */
    @Transactional
    public void unlockRewardIfVerified(User referredUser) {
        if (referredUser == null || !referredUser.isEmailVerified()) {
            return;
        }
        referralRepository.findByReferred_Id(referredUser.getId()).ifPresent(referral -> {
            if ("REWARDED".equals(referral.getStatus())) {
                return;
            }
            CouponProgramSettings settings = settingsService.current();
            unlockRewardForReferral(referral, settings);
        });
    }

    private void unlockRewardForReferral(Referral referral, CouponProgramSettings settings) {
        if (referral.getReferrer() == null) {
            return;
        }
        if (!settings.isReferralProgramEnabled()) {
            return;
        }
        if ("REWARDED".equals(referral.getStatus())) {
            return;
        }
        UserRewardCoupon coupon = rewardCouponService.issueForReferral(
                referral.getReferrer(), referral.getId(), settings);
        referral.setStatus("REWARDED");
        referral.setRewardedAt(Instant.now());
        referral.setRewardCouponId(coupon.getId());
        referralRepository.save(referral);
        log.info("Unlocked referral reward coupon {} for referrer {} (referred user {})",
                coupon.getCode(), referral.getReferrer().getId(), referral.getReferred().getId());
    }

    private String generatePersonalCode(User user) {
        String raw = StringUtils.hasText(user.getName()) ? user.getName() : user.getEmail();
        String prefix = raw == null ? "USER" : raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (prefix.length() > 4) {
            prefix = prefix.substring(0, 4);
        }
        if (prefix.length() < 2) {
            prefix = "CS";
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder suffix = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            String candidate = "CS-" + prefix + suffix;
            if (!referralCodeRepository.existsByCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw ApiException.unavailable("Could not generate referral code");
    }

    private static String maskEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return "User";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
        }
        String local = email.substring(0, at);
        String visible = local.substring(0, Math.min(2, local.length()));
        return visible + "***" + email.substring(at);
    }
}
