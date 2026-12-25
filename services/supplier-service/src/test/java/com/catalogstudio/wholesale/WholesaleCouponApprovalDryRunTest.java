package com.catalogstudio.wholesale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.PlatformCouponClient;
import com.catalogstudio.supplier.client.PlatformCouponClient.CouponConfig;
import com.catalogstudio.supplier.client.PlatformCouponClient.RewardCouponDiscount;
import com.catalogstudio.wholesale.dto.CouponCreateRequest;
import com.catalogstudio.wholesale.entity.WholesaleCoupon;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleCouponRedemptionRepository;
import com.catalogstudio.wholesale.repository.WholesaleCouponRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import com.catalogstudio.wholesale.service.WholesaleAccessService;
import com.catalogstudio.wholesale.service.WholesaleCouponService;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WholesaleCouponApprovalDryRunTest {

    private WholesaleAccessService accessService;
    private WholesaleStoreRepository storeRepository;
    private WholesaleCouponRepository couponRepository;
    private WholesaleCouponRedemptionRepository redemptionRepository;
    private PlatformCouponClient platformCouponClient;
    private WholesaleCouponService service;

    private WholesaleStore store;

    @BeforeEach
    void setUp() {
        accessService = mock(WholesaleAccessService.class);
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);
        storeRepository = mock(WholesaleStoreRepository.class);
        couponRepository = mock(WholesaleCouponRepository.class);
        redemptionRepository = mock(WholesaleCouponRedemptionRepository.class);
        platformCouponClient = mock(PlatformCouponClient.class);
        service = new WholesaleCouponService(
                accessService, workspace, storeRepository, couponRepository, redemptionRepository, platformCouponClient);

        store = WholesaleStore.builder()
                .id(10L)
                .uuid(UUID.randomUUID())
                .ownerUserId(100L)
                .storeName("Asha Textiles")
                .slug("asha-textiles")
                .build();
        when(storeRepository.findByOwnerUserId(100L)).thenReturn(Optional.of(store));
        when(storeRepository.findById(10L)).thenReturn(Optional.of(store));
        when(workspace.requireVisibleStore(100L, StorePermission.COUPON_MANAGE)).thenReturn(store);
        when(workspace.requireWritableStore(100L, StorePermission.COUPON_MANAGE)).thenReturn(store);
        when(platformCouponClient.fetchConfig()).thenReturn(CouponConfig.allEnabled());
    }

    @Test
    void supplierRaisedCouponStartsPendingAndBlocksBuyerUntilAdminApproves() {
        when(couponRepository.existsByStoreIdAndCodeIgnoreCase(10L, "FESTIVE20")).thenReturn(false);
        when(couponRepository.saveAndFlush(any(WholesaleCoupon.class))).thenAnswer(inv -> {
            WholesaleCoupon c = inv.getArgument(0);
            if (c.getId() == null) c.setId(55L);
            if (c.getUuid() == null) c.setUuid(UUID.randomUUID());
            return c;
        });

        var created = service.create(100L, new CouponCreateRequest(
                "festive20", "PERCENT", new BigDecimal("20"),
                BigDecimal.ZERO, new BigDecimal("500"), null, null, 100, true));

        assertThat(created.approvalStatus()).isEqualTo(WholesaleCouponService.STATUS_PENDING);

        // Buyer cannot use while PENDING_APPROVAL
        WholesaleCoupon pending = WholesaleCoupon.builder()
                .id(55L).uuid(created.id()).storeId(10L).code("FESTIVE20")
                .discountType("PERCENT").discountValue(new BigDecimal("20"))
                .minOrder(BigDecimal.ZERO).maxDiscount(new BigDecimal("500"))
                .active(true).oneTimePerBuyer(true).approvalStatus(WholesaleCouponService.STATUS_PENDING)
                .build();
        when(couponRepository.findByStoreIdAndCodeIgnoreCase(10L, "FESTIVE20")).thenReturn(Optional.of(pending));
        when(couponRepository.findByUuid(created.id())).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.apply(10L, 200L, "FESTIVE20", new BigDecimal("1000"), false))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("pending admin approval");

        // Admin approves -> buyer can apply (20% of 1000 = 200)
        var approved = service.approve(created.id(), 1L);
        assertThat(approved.approvalStatus()).isEqualTo(WholesaleCouponService.STATUS_APPROVED);

        var applied = service.apply(10L, 200L, "FESTIVE20", new BigDecimal("1000"), false);
        assertThat(applied.discountAmount()).isEqualByComparingTo("200.00");

        // Once buyer has used it, 1-time-per-buyer blocks second redemption
        when(redemptionRepository.existsByCouponIdAndBuyerUserId(55L, 200L)).thenReturn(true);
        assertThatThrownBy(() -> service.apply(10L, 200L, "FESTIVE20", new BigDecimal("1000"), false))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already used");
    }

    @Test
    void buyerCanRedeemCrossServicePlatformReferralCouponOnWholesaleOrder() {
        when(couponRepository.findByStoreIdAndCodeIgnoreCase(10L, "RW-ABCD1234")).thenReturn(Optional.empty());
        when(platformCouponClient.previewRewardCoupon(eq(200L), eq("RW-ABCD1234"), eq(new BigDecimal("2000")), eq(null)))
                .thenReturn(new RewardCouponDiscount("RW-ABCD1234", "PERCENT", new BigDecimal("20"),
                        new BigDecimal("400.00"), "20% off (referral reward)"));
        when(platformCouponClient.redeemRewardCoupon(eq(200L), eq("RW-ABCD1234"), eq(new BigDecimal("2000")), eq("WS-001")))
                .thenReturn(new RewardCouponDiscount("RW-ABCD1234", "PERCENT", new BigDecimal("20"),
                        new BigDecimal("400.00"), "20% off (referral reward)"));

        var applied = service.apply(10L, 200L, "RW-ABCD1234", new BigDecimal("2000"), false);
        assertThat(applied.platformReward()).isTrue();
        assertThat(applied.discountAmount()).isEqualByComparingTo("400.00");

        service.redeem(applied, 200L, 999L, "WS-001", new BigDecimal("2000"));
        verify(platformCouponClient).redeemRewardCoupon(200L, "RW-ABCD1234", new BigDecimal("2000"), "WS-001");
        verify(redemptionRepository).saveAndFlush(any());
    }
}
