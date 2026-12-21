package com.catalogstudio.subscription.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import com.catalogstudio.subscription.dto.PriceBreakdown;
import com.catalogstudio.subscription.entity.BillingPromoCode;
import com.catalogstudio.subscription.entity.BillingSettings;
import com.catalogstudio.subscription.entity.SubscriptionPlan;
import com.catalogstudio.subscription.repository.BillingPromoCodeRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PricingService {

    private static final RoundingMode MONEY = RoundingMode.HALF_UP;

    private final BillingPromoCodeRepository promoRepository;
    private final BillingSettingsService billingSettingsService;
    private final CouponSettingsService couponSettingsService;
    private final RewardCouponService rewardCouponService;

    @Transactional(readOnly = true)
    public PriceBreakdown quote(SubscriptionPlan plan, String promoCode) {
        return quote(plan, promoCode, null);
    }

    @Transactional(readOnly = true)
    public PriceBreakdown quoteAmount(BigDecimal amount) {
        return quoteAmount(amount, null, null);
    }

    @Transactional(readOnly = true)
    public PriceBreakdown quote(SubscriptionPlan plan, String promoCode, Long userId) {
        return quoteAmount(plan.getPrice(), promoCode, userId);
    }

    @Transactional(readOnly = true)
    public PriceBreakdown quoteAmount(BigDecimal amount, String promoCode, Long userId) {
        BillingSettings billing = billingSettingsService.current();
        BigDecimal base = money(amount);
        BigDecimal discount = BigDecimal.ZERO.setScale(2, MONEY);
        String code = null;
        String label = null;

        if (StringUtils.hasText(promoCode)) {
            if (!couponSettingsService.current().isCheckoutCouponsEnabled()) {
                throw ApiException.badRequest("Coupons are currently disabled");
            }
            if (rewardCouponService.findIfRewardCoupon(promoCode).isPresent()) {
                RewardDiscountQuote rewardQuote = rewardCouponService.quoteForUser(userId, promoCode, base, null);
                discount = rewardQuote.discountAmount();
                code = rewardQuote.code();
                label = rewardQuote.label();
            } else {
                BillingPromoCode promo = resolvePromo(promoCode);
                discount = discountFor(base, promo);
                code = promo.getCode();
                label = "PERCENT".equalsIgnoreCase(promo.getDiscountType())
                        ? promo.getDiscountValue().stripTrailingZeros().toPlainString() + "% off"
                        : "₹" + promo.getDiscountValue().stripTrailingZeros().toPlainString() + " off";
            }
        }

        if (discount.compareTo(base) > 0) {
            discount = base;
        }
        BigDecimal afterDiscount = base.subtract(discount);
        BigDecimal servicePct = money(billing.getServiceChargePercent());
        BigDecimal gstPct = money(billing.getGstPercent());
        BigDecimal serviceCharge = afterDiscount
                .multiply(servicePct)
                .divide(BigDecimal.valueOf(100), 2, MONEY);
        BigDecimal taxable = afterDiscount.add(serviceCharge);
        BigDecimal gst = taxable
                .multiply(gstPct)
                .divide(BigDecimal.valueOf(100), 2, MONEY);
        BigDecimal total = taxable.add(gst);
        return new PriceBreakdown(
                base,
                discount,
                serviceCharge,
                gst,
                total,
                servicePct,
                gstPct,
                code,
                label,
                billing.getCompanyLegalName(),
                billing.getCompanyGstin(),
                billing.getParentCompanyName()
        );
    }

    @Transactional
    public void reserveIfRewardCoupon(Long userId, String promoCode, String orderId) {
        if (!StringUtils.hasText(promoCode)) {
            return;
        }
        if (rewardCouponService.findIfRewardCoupon(promoCode).isPresent()) {
            rewardCouponService.reserve(userId, promoCode, orderId);
        }
    }

    @Transactional
    public void consumePromo(String promoCode) {
        consumePromo(null, promoCode, BigDecimal.ZERO, "SUBSCRIPTION", null);
    }

    @Transactional
    public void consumePromo(Long userId, String promoCode, BigDecimal baseAmount, String paymentType, String reference) {
        if (!StringUtils.hasText(promoCode)) {
            return;
        }
        if (rewardCouponService.findIfRewardCoupon(promoCode).isPresent()) {
            rewardCouponService.redeemAtomically(userId, promoCode, baseAmount, paymentType, reference);
            return;
        }
        BillingPromoCode promo = resolvePromo(promoCode);
        if (promo == null) {
            return;
        }
        promo.setUsedCount(promo.getUsedCount() + 1);
        if (promo.getMaxUses() != null && promo.getUsedCount() >= promo.getMaxUses()) {
            promo.setStatus("DISABLED");
        }
    }

    private BillingPromoCode resolvePromo(String promoCode) {
        if (!StringUtils.hasText(promoCode)) {
            return null;
        }
        BillingPromoCode promo = promoRepository.findByCodeIgnoreCase(promoCode.trim())
                .orElseThrow(() -> ApiException.badRequest("Promo code is not valid"));
        if (!promo.isUsableToday()) {
            throw ApiException.badRequest("This promo code is expired or no longer available");
        }
        return promo;
    }

    private BigDecimal discountFor(BigDecimal base, BillingPromoCode promo) {
        if (promo == null || promo.getDiscountValue() == null) {
            return BigDecimal.ZERO.setScale(2, MONEY);
        }
        if ("FIXED".equalsIgnoreCase(promo.getDiscountType())) {
            return money(promo.getDiscountValue());
        }
        return base.multiply(money(promo.getDiscountValue()))
                .divide(BigDecimal.valueOf(100), 2, MONEY);
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, MONEY);
        }
        return value.setScale(2, MONEY);
    }
}
