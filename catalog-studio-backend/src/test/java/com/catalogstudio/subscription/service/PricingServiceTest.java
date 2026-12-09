package com.catalogstudio.subscription.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.catalogstudio.referral.entity.CouponProgramSettings;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.subscription.dto.PriceBreakdown;
import com.catalogstudio.subscription.entity.BillingPromoCode;
import com.catalogstudio.subscription.entity.BillingSettings;
import com.catalogstudio.subscription.entity.SubscriptionPlan;
import com.catalogstudio.subscription.repository.BillingPromoCodeRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricingServiceTest {

    @Mock
    private BillingPromoCodeRepository promoRepository;
    @Mock
    private BillingSettingsService billingSettingsService;
    @Mock
    private CouponSettingsService couponSettingsService;
    @Mock
    private RewardCouponService rewardCouponService;

    private PricingService pricingService;

    @BeforeEach
    void setUp() {
        pricingService = new PricingService(
                promoRepository, billingSettingsService, couponSettingsService, rewardCouponService);
        BillingSettings billing = BillingSettings.builder()
                .serviceChargePercent(BigDecimal.ZERO)
                .gstPercent(new BigDecimal("18"))
                .companyLegalName("Catalog Studio")
                .companyGstin("19CMZPM0096H1ZA")
                .parentCompanyName("Shritaji")
                .build();
        when(billingSettingsService.current()).thenReturn(billing);
        lenient().when(couponSettingsService.current()).thenReturn(CouponProgramSettings.builder()
                .checkoutCouponsEnabled(true)
                .build());
    }

    @Test
    void promoCodeAppliesTenPercentOffPro() {
        SubscriptionPlan plan = SubscriptionPlan.builder()
                .uuid(UUID.randomUUID())
                .name("PRO")
                .price(new BigDecimal("499.00"))
                .billingCycle("MONTHLY")
                .status("ACTIVE")
                .build();
        BillingPromoCode promo = BillingPromoCode.builder()
                .uuid(UUID.randomUUID())
                .code("SAVE10")
                .discountType("PERCENT")
                .discountValue(new BigDecimal("10"))
                .status("ACTIVE")
                .build();
        when(rewardCouponService.findIfRewardCoupon("SAVE10")).thenReturn(Optional.empty());
        when(promoRepository.findByCodeIgnoreCase("SAVE10")).thenReturn(Optional.of(promo));

        PriceBreakdown quote = pricingService.quote(plan, "SAVE10");

        assertEquals(new BigDecimal("499.00"), quote.baseAmount());
        assertEquals(new BigDecimal("49.90"), quote.discountAmount());
        assertEquals(new BigDecimal("0.00"), quote.serviceCharge());
        assertEquals(new BigDecimal("80.84"), quote.gstAmount());
        assertEquals(new BigDecimal("529.94"), quote.totalAmount());
        assertEquals("SAVE10", quote.promoCode());
    }

    @Test
    void noPromoLeavesFullPlanPricePlusGst() {
        SubscriptionPlan plan = SubscriptionPlan.builder()
                .uuid(UUID.randomUUID())
                .name("PRO")
                .price(new BigDecimal("499.00"))
                .billingCycle("MONTHLY")
                .status("ACTIVE")
                .build();

        PriceBreakdown quote = pricingService.quote(plan, null);

        assertEquals(new BigDecimal("499.00"), quote.baseAmount());
        assertEquals(new BigDecimal("0.00"), quote.discountAmount());
        assertEquals(new BigDecimal("89.82"), quote.gstAmount());
        assertEquals(new BigDecimal("588.82"), quote.totalAmount());
        assertNull(quote.promoCode());
    }
}
