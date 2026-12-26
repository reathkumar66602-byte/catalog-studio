package com.catalogstudio.referral;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.referral.entity.CouponProgramSettings;
import com.catalogstudio.referral.entity.Referral;
import com.catalogstudio.referral.entity.ReferralCode;
import com.catalogstudio.referral.entity.UserRewardCoupon;
import com.catalogstudio.referral.repository.ReferralCodeRepository;
import com.catalogstudio.referral.repository.ReferralRepository;
import com.catalogstudio.referral.repository.UserRewardCouponRepository;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.referral.service.ReferralService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReferralAndRewardCouponDryRunTest {

    private UserRewardCouponRepository couponRepo;
    private ReferralCodeRepository codeRepo;
    private ReferralRepository referralRepo;
    private UserRepository userRepo;
    private CouponSettingsService settingsService;
    private RewardCouponService rewardCouponService;
    private ReferralService referralService;

    private User userA;
    private User userB;
    private CouponProgramSettings settings;

    @BeforeEach
    void setUp() {
        couponRepo = mock(UserRewardCouponRepository.class);
        codeRepo = mock(ReferralCodeRepository.class);
        referralRepo = mock(ReferralRepository.class);
        userRepo = mock(UserRepository.class);
        settingsService = mock(CouponSettingsService.class);
        rewardCouponService = new RewardCouponService(couponRepo, settingsService);
        referralService = new ReferralService(codeRepo, referralRepo, userRepo, settingsService, rewardCouponService);

        userA = User.builder().id(1L).uuid(UUID.randomUUID()).email("a@store.in").name("User A").emailVerified(true).build();
        userB = User.builder().id(2L).uuid(UUID.randomUUID()).email("b@store.in").name("User B").emailVerified(false).build();
        settings = CouponProgramSettings.builder()
                .referralProgramEnabled(true)
                .signupCouponEnabled(true)
                .checkoutCouponsEnabled(true)
                .landingDiscountsEnabled(true)
                .referralRewardType("PERCENT")
                .referralRewardValue(new BigDecimal("50.00"))
                .referralMaxDiscount(new BigDecimal("500.00"))
                .referralExpiryDays(30)
                .build();
        when(settingsService.current()).thenReturn(settings);
        when(couponRepo.existsByCodeIgnoreCase(any())).thenReturn(false);
        when(couponRepo.save(any(UserRewardCoupon.class))).thenAnswer(inv -> {
            UserRewardCoupon c = inv.getArgument(0);
            if (c.getId() == null) c.setId(77L);
            if (c.getUuid() == null) c.setUuid(UUID.randomUUID());
            return c;
        });
    }

    @Test
    void blocksSelfReferral() {
        ReferralCode codeA = ReferralCode.builder().user(userA).code("CS-USERA123").status("ACTIVE").build();
        when(codeRepo.findByCodeIgnoreCase("CS-USERA123")).thenReturn(Optional.of(codeA));

        assertThatThrownBy(() -> referralService.recordSignupReferral(userA, "CS-USERA123", true))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("your own referral code");
    }

    @Test
    void rewardUnlocksOnlyAfterVerificationAndSnapshotsDiscount() {
        ReferralCode codeA = ReferralCode.builder().user(userA).code("CS-USERA123").status("ACTIVE").build();
        when(codeRepo.findByCodeIgnoreCase("CS-USERA123")).thenReturn(Optional.of(codeA));
        when(referralRepo.existsByReferredId(2L)).thenReturn(false);
        Referral savedRef = Referral.builder()
                .id(10L).referrer(userA).referred(userB).referralCode("CS-USERA123").status("PENDING_VERIFICATION").build();
        when(referralRepo.save(any(Referral.class))).thenReturn(savedRef);
        when(referralRepo.findByReferred_Id(2L)).thenReturn(Optional.of(savedRef));

        // 1. Signup before OTP verification -> stays PENDING_VERIFICATION
        referralService.recordSignupReferral(userB, "CS-USERA123", false);
        assertThat(savedRef.getStatus()).isEqualTo("PENDING_VERIFICATION");

        // 2. OTP verified -> unlocks 50% reward coupon for User A
        userB.setEmailVerified(true);
        referralService.unlockRewardIfVerified(userB);
        assertThat(savedRef.getStatus()).isEqualTo("REWARDED");
        assertThat(savedRef.getRewardCouponId()).isEqualTo(77L);
    }

    @Test
    void reserveBlocksParallelUseReleaseRestoresAndRedeemIsStrictlySingleUse() {
        UserRewardCoupon coupon = UserRewardCoupon.builder()
                .id(77L).uuid(UUID.randomUUID()).owner(userA).code("RW-TEST1234")
                .discountType("PERCENT").discountValue(new BigDecimal("50.00"))
                .maxDiscount(new BigDecimal("500.00"))
                .status("ACTIVE")
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();
        when(couponRepo.findByCodeIgnoreCase("RW-TEST1234")).thenReturn(Optional.of(coupon));
        when(couponRepo.lockByCodeIgnoreCase("RW-TEST1234")).thenReturn(Optional.of(coupon));
        when(couponRepo.findByReservedForOrder("ORD-1")).thenReturn(Optional.of(coupon));

        // Max discount cap check: 50% of 5000 = 2500 -> capped at 500.00
        var quote = rewardCouponService.quoteForUser(1L, "RW-TEST1234", new BigDecimal("5000"), null);
        assertThat(quote.discountAmount()).isEqualByComparingTo("500.00");

        // Reserve for ORD-1 -> blocks another parallel order ORD-2
        rewardCouponService.reserve(1L, "RW-TEST1234", "ORD-1");
        assertThat(coupon.getStatus()).isEqualTo("RESERVED");
        assertThatThrownBy(() -> rewardCouponService.quoteForUser(1L, "RW-TEST1234", new BigDecimal("1000"), "ORD-2"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("locked by another checkout");

        // Payment fails -> releaseByOrder restores to ACTIVE
        rewardCouponService.releaseByOrder("ORD-1");
        assertThat(coupon.getStatus()).isEqualTo("ACTIVE");

        // Redeem on successful payment -> permanently USED (50% of 1000 = 500.00), second use rejected
        var redeemed = rewardCouponService.redeemAtomically(
                1L, "RW-TEST1234", new BigDecimal("1000"), "SUBSCRIPTION", "ORD-3");
        assertThat(redeemed.discountAmount()).isEqualByComparingTo("500.00");
        assertThat(coupon.getStatus()).isEqualTo("USED");

        assertThatThrownBy(() -> rewardCouponService.redeemAtomically(
                1L, "RW-TEST1234", new BigDecimal("1000"), "WHOLESALE_ORDER", "ORD-4"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been used");
    }
}
