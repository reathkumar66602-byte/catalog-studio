package com.catalogstudio.referral.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.referral.dto.RewardCouponResponse;
import com.catalogstudio.referral.entity.CouponProgramSettings;
import com.catalogstudio.referral.entity.UserRewardCoupon;
import com.catalogstudio.referral.repository.UserRewardCouponRepository;
import com.catalogstudio.user.entity.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class RewardCouponService {

    private static final RoundingMode MONEY = RoundingMode.HALF_UP;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration RESERVATION_TTL = Duration.ofMinutes(60);

    private final UserRewardCouponRepository couponRepository;
    private final CouponSettingsService settingsService;

    @Transactional
    public UserRewardCoupon issueForReferral(User owner, Long referralId, CouponProgramSettings settings) {
        String code = generateUniqueCode();
        Instant expiresAt = settings.getReferralExpiryDays() != null && settings.getReferralExpiryDays() > 0
                ? Instant.now().plus(settings.getReferralExpiryDays(), ChronoUnit.DAYS)
                : null;
        UserRewardCoupon coupon = UserRewardCoupon.builder()
                .owner(owner)
                .referralId(referralId)
                .code(code)
                .discountType(settings.getReferralRewardType())
                .discountValue(money(settings.getReferralRewardValue()))
                .maxDiscount(settings.getReferralMaxDiscount() == null ? null : money(settings.getReferralMaxDiscount()))
                .status("ACTIVE")
                .expiresAt(expiresAt)
                .build();
        UserRewardCoupon saved = couponRepository.save(coupon);
        log.info("Issued 1-time reward coupon {} ({} {}) to user {}",
                saved.getCode(), saved.getDiscountValue(), saved.getDiscountType(), owner.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<RewardCouponResponse> listForUser(Long userId) {
        Instant now = Instant.now();
        return couponRepository.findByOwner_IdOrderByCreatedAtDesc(userId).stream()
                .map(c -> toView(c, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RewardCouponResponse> listActiveForUser(Long userId) {
        if (!settingsService.current().isCheckoutCouponsEnabled()) {
            return List.of();
        }
        Instant now = Instant.now();
        return couponRepository.findByOwner_IdOrderByCreatedAtDesc(userId).stream()
                .filter(c -> isUsable(c, now, null))
                .map(c -> toView(c, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<UserRewardCoupon> findIfRewardCoupon(String rawCode) {
        if (!StringUtils.hasText(rawCode)) {
            return Optional.empty();
        }
        return couponRepository.findByCodeIgnoreCase(rawCode.trim());
    }

    /**
     * Validates a user-owned single-use reward coupon and calculates discount for {@code baseAmount}.
     */
    @Transactional(readOnly = true)
    public RewardDiscountQuote quoteForUser(Long userId, String rawCode, BigDecimal baseAmount, String orderRef) {
        assertCheckoutCouponsEnabled();
        if (!StringUtils.hasText(rawCode)) {
            throw ApiException.badRequest("Coupon code is required");
        }
        UserRewardCoupon coupon = couponRepository.findByCodeIgnoreCase(rawCode.trim())
                .orElseThrow(() -> ApiException.badRequest("Coupon code is not valid"));
        assertUsableForUser(coupon, userId, Instant.now(), orderRef);
        BigDecimal discount = computeDiscount(coupon, baseAmount);
        return new RewardDiscountQuote(
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                discount,
                labelFor(coupon)
        );
    }

    /**
     * Reserves a reward coupon during online payment initiation so it cannot be double-used in parallel tabs.
     */
    @Transactional
    public void reserve(Long userId, String rawCode, String orderRef) {
        if (!StringUtils.hasText(rawCode)) {
            return;
        }
        UserRewardCoupon coupon = couponRepository.lockByCodeIgnoreCase(rawCode.trim()).orElse(null);
        if (coupon == null) {
            return;
        }
        assertCheckoutCouponsEnabled();
        Instant now = Instant.now();
        assertUsableForUser(coupon, userId, now, orderRef);
        coupon.setStatus("RESERVED");
        coupon.setReservedForOrder(orderRef);
        coupon.setReservedAt(now);
        couponRepository.save(coupon);
    }

    /**
     * Releases a reserved coupon if payment fails or is cancelled.
     */
    @Transactional
    public void release(String rawCode, String orderRef) {
        if (!StringUtils.hasText(rawCode)) {
            return;
        }
        couponRepository.lockByCodeIgnoreCase(rawCode.trim()).ifPresent(coupon -> {
            if ("RESERVED".equals(coupon.getStatus())
                    && (orderRef == null || orderRef.equals(coupon.getReservedForOrder()))) {
                coupon.setStatus("ACTIVE");
                coupon.setReservedForOrder(null);
                coupon.setReservedAt(null);
                couponRepository.save(coupon);
            }
        });
    }

    /**
     * Releases any reward coupon reserved for a failed/cancelled gateway order id.
     */
    @Transactional
    public void releaseByOrder(String orderRef) {
        if (!StringUtils.hasText(orderRef)) {
            return;
        }
        couponRepository.findByReservedForOrder(orderRef.trim()).ifPresent(coupon -> {
            if ("RESERVED".equals(coupon.getStatus())) {
                coupon.setStatus("ACTIVE");
                coupon.setReservedForOrder(null);
                coupon.setReservedAt(null);
                couponRepository.save(coupon);
                log.info("Released reserved reward coupon {} after failed/cancelled order {}",
                        coupon.getCode(), orderRef);
            }
        });
    }

    /**
     * Permanently consumes a reward coupon once payment/order succeeds. Returns discount applied.
     */
    @Transactional
    public RewardDiscountQuote redeemAtomically(
            Long userId,
            String rawCode,
            BigDecimal baseAmount,
            String paymentType,
            String reference
    ) {
        assertCheckoutCouponsEnabled();
        UserRewardCoupon coupon = couponRepository.lockByCodeIgnoreCase(rawCode.trim())
                .orElseThrow(() -> ApiException.badRequest("Coupon code is not valid"));
        Instant now = Instant.now();
        // Idempotent if already redeemed for the exact same reference
        if ("USED".equals(coupon.getStatus())
                && reference != null
                && reference.equals(coupon.getUsedReference())) {
            BigDecimal applied = coupon.getDiscountApplied() == null
                    ? computeDiscount(coupon, baseAmount)
                    : coupon.getDiscountApplied();
            return new RewardDiscountQuote(
                    coupon.getCode(),
                    coupon.getDiscountType(),
                    coupon.getDiscountValue(),
                    applied,
                    labelFor(coupon));
        }
        assertUsableForUser(coupon, userId, now, reference);
        BigDecimal discount = computeDiscount(coupon, baseAmount);
        coupon.setStatus("USED");
        coupon.setUsedAt(now);
        coupon.setUsedPaymentType(paymentType);
        coupon.setUsedReference(reference);
        coupon.setDiscountApplied(discount);
        coupon.setReservedForOrder(null);
        coupon.setReservedAt(null);
        couponRepository.save(coupon);
        log.info("Consumed 1-time reward coupon {} for user {} on {} ref={} discount={}",
                coupon.getCode(), userId, paymentType, reference, discount);
        return new RewardDiscountQuote(
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                discount,
                labelFor(coupon));
    }

    public BigDecimal computeDiscount(UserRewardCoupon coupon, BigDecimal baseAmount) {
        BigDecimal base = money(baseAmount);
        BigDecimal discount;
        if ("FIXED".equalsIgnoreCase(coupon.getDiscountType())) {
            discount = money(coupon.getDiscountValue());
        } else {
            discount = base.multiply(money(coupon.getDiscountValue()))
                    .divide(BigDecimal.valueOf(100), 2, MONEY);
        }
        if (coupon.getMaxDiscount() != null && coupon.getMaxDiscount().signum() > 0) {
            discount = discount.min(money(coupon.getMaxDiscount()));
        }
        return discount.min(base).max(BigDecimal.ZERO.setScale(2, MONEY));
    }

    public String labelFor(UserRewardCoupon coupon) {
        String val = coupon.getDiscountValue().stripTrailingZeros().toPlainString();
        if ("PERCENT".equalsIgnoreCase(coupon.getDiscountType())) {
            if (coupon.getMaxDiscount() != null && coupon.getMaxDiscount().signum() > 0) {
                String cap = coupon.getMaxDiscount().stripTrailingZeros().toPlainString();
                return val + "% off (up to ₹" + cap + ", referral reward)";
            }
            return val + "% off (referral reward)";
        }
        return "₹" + val + " off (referral reward)";
    }

    private void assertCheckoutCouponsEnabled() {
        if (!settingsService.current().isCheckoutCouponsEnabled()) {
            throw ApiException.badRequest("Coupons are currently disabled");
        }
    }

    private void assertUsableForUser(UserRewardCoupon coupon, Long userId, Instant now, String orderRef) {
        if (userId == null || !coupon.getOwner().getId().equals(userId)) {
            throw ApiException.badRequest("This reward coupon belongs to another account");
        }
        if ("USED".equals(coupon.getStatus())) {
            throw ApiException.badRequest("This coupon has already been used and cannot be applied again");
        }
        if ("REVOKED".equals(coupon.getStatus())) {
            throw ApiException.badRequest("This coupon is no longer valid");
        }
        if (coupon.isExpired(now) || "EXPIRED".equals(coupon.getStatus())) {
            throw ApiException.badRequest("This coupon has expired");
        }
        if ("RESERVED".equals(coupon.getStatus())) {
            boolean sameOrder = orderRef != null && orderRef.equals(coupon.getReservedForOrder());
            boolean stale = coupon.getReservedAt() != null
                    && coupon.getReservedAt().plus(RESERVATION_TTL).isBefore(now);
            if (!sameOrder && !stale) {
                throw ApiException.badRequest("This coupon is currently locked by another checkout in progress");
            }
        }
    }

    private boolean isUsable(UserRewardCoupon coupon, Instant now, String orderRef) {
        if (coupon.isExpired(now)) {
            return false;
        }
        if ("ACTIVE".equals(coupon.getStatus())) {
            return true;
        }
        if ("RESERVED".equals(coupon.getStatus())) {
            boolean sameOrder = orderRef != null && orderRef.equals(coupon.getReservedForOrder());
            boolean stale = coupon.getReservedAt() != null
                    && coupon.getReservedAt().plus(RESERVATION_TTL).isBefore(now);
            return sameOrder || stale;
        }
        return false;
    }

    private RewardCouponResponse toView(UserRewardCoupon coupon, Instant now) {
        String effectiveStatus = "ACTIVE".equals(coupon.getStatus()) && coupon.isExpired(now)
                ? "EXPIRED"
                : coupon.getStatus();
        return new RewardCouponResponse(
                coupon.getUuid(),
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMaxDiscount(),
                effectiveStatus,
                coupon.getUsedPaymentType(),
                coupon.getUsedReference(),
                coupon.getDiscountApplied(),
                coupon.getUsedAt(),
                coupon.getExpiresAt(),
                coupon.getCreatedAt()
        );
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 15; attempt++) {
            StringBuilder sb = new StringBuilder("RW-");
            for (int i = 0; i < 8; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            String candidate = sb.toString().toUpperCase(Locale.ROOT);
            if (!couponRepository.existsByCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw ApiException.unavailable("Could not generate a unique reward coupon");
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, MONEY) : value.setScale(2, MONEY);
    }

    public record RewardDiscountQuote(
            String code,
            String discountType,
            BigDecimal discountValue,
            BigDecimal discountAmount,
            String label
    ) {}
}
