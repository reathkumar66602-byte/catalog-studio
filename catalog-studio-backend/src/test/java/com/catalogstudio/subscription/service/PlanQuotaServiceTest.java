package com.catalogstudio.subscription.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.analysis.repository.ProductAnalysisRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.shoot.entity.ProductShoot;
import com.catalogstudio.shoot.repository.ProductShootRepository;
import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PlanQuotaServiceTest {

    private SubscriptionAccessService accessService;
    private ProductShootRepository shootRepository;
    private ProductAnalysisRepository analysisRepository;
    private UserRepository userRepository;
    private PlanQuotaService quotaService;

    private User seller;
    private User admin;

    @BeforeEach
    void setUp() {
        accessService = mock(SubscriptionAccessService.class);
        shootRepository = mock(ProductShootRepository.class);
        analysisRepository = mock(ProductAnalysisRepository.class);
        userRepository = mock(UserRepository.class);
        quotaService = new PlanQuotaService(accessService, shootRepository, analysisRepository, userRepository);

        seller = User.builder()
                .id(42L)
                .uuid(UUID.randomUUID())
                .email("seller@store.in")
                .role(User.Role.SELLER)
                .build();
        admin = User.builder()
                .id(1L)
                .uuid(UUID.randomUUID())
                .email("admin@catalogstudio.in")
                .role(User.Role.SUPERADMIN)
                .build();

        when(shootRepository.acquireQuotaLock(anyLong())).thenReturn(1);
        when(shootRepository.save(any(ProductShoot.class))).thenAnswer(inv -> {
            ProductShoot s = inv.getArgument(0);
            s.setId(99L);
            return s;
        });
    }

    @Test
    void reservesShootWithinBasicPlusMonthlyQuota() {
        when(accessService.statusOf(seller)).thenReturn(entitledStatus("BASIC_PLUS", "Basic Plus", 4, 15));
        when(shootRepository.countUsedShootPhotosSince(eq(42L), any(), any())).thenReturn(2L);

        ProductShoot reserved = quotaService.reserveShoot(seller, "SINGLE", "26-32", false, false, 2);

        assertThat(reserved.getStatus()).isEqualTo("PENDING");
        assertThat(reserved.getPlannedPhotos()).isEqualTo(2);
        verify(shootRepository).acquireQuotaLock(anyLong());
    }

    @Test
    void blocksShootWhenRequestedAnglesExceedRemainingQuota() {
        when(accessService.statusOf(seller)).thenReturn(entitledStatus("BASIC_PLUS", "Basic Plus", 4, 15));
        when(shootRepository.countUsedShootPhotosSince(eq(42L), any(), any())).thenReturn(3L);

        assertThatThrownBy(() -> quotaService.reserveShoot(seller, "SINGLE", "26-32", false, false, 2))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED))
                .hasMessageContaining("needs 2 photos")
                .hasMessageContaining("1 shoot photo left");
    }

    @Test
    void blocksBasicPlanSecondShootPhoto() {
        when(accessService.statusOf(seller)).thenReturn(entitledStatus("BASIC", "Basic", 1, 5));
        when(shootRepository.countUsedShootPhotosSince(eq(42L), any(), any())).thenReturn(1L);

        assertThatThrownBy(() -> quotaService.precheckShootQuota(seller, 1))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED))
                .hasMessageContaining("1/1 used");
    }

    @Test
    void blocksAiAnalysisWhenMonthlyLimitReached() {
        when(accessService.statusOf(seller)).thenReturn(entitledStatus("BASIC", "Basic", 1, 5));
        when(analysisRepository.countUsedAnalysesSince(eq(42L), any(), any())).thenReturn(5L);

        assertThatThrownBy(() -> quotaService.assertAndLockAiAnalysisQuota(seller))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED))
                .hasMessageContaining("5/5 used");
    }

    @Test
    void blocksExpiredSellerOnAiAnalysisAndShoot() {
        when(accessService.statusOf(seller)).thenReturn(expiredStatus("BASIC"));

        assertThatThrownBy(() -> quotaService.assertAndLockAiAnalysisQuota(seller))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED))
                .hasMessageContaining("expired");

        assertThatThrownBy(() -> quotaService.precheckShootQuota(seller, 1))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED))
                .hasMessageContaining("expired");
    }

    @Test
    void staffUsersBypassMonthlyQuotas() {
        when(accessService.statusOf(admin)).thenReturn(entitledStatus("BUSINESS", "Business", 65, 200));
        when(shootRepository.countUsedShootPhotosSince(eq(1L), any(), any())).thenReturn(999L);
        when(analysisRepository.countUsedAnalysesSince(eq(1L), any(), any())).thenReturn(999L);

        quotaService.precheckShootQuota(admin, 4);
        ProductShoot reserved = quotaService.reserveShoot(admin, "SINGLE", "26-32", false, false, 4);
        quotaService.assertAndLockAiAnalysisQuota(admin);
        PlanQuotaService.QuotaSnapshot snap = quotaService.snapshot(admin);

        assertThat(reserved.getPlannedPhotos()).isEqualTo(4);
        assertThat(snap.unlimited()).isTrue();
    }

    private static SubscriptionStatusResponse entitledStatus(String plan, String displayName, int shoots, int ai) {
        return new SubscriptionStatusResponse(
                plan,
                "ACTIVE",
                "ACTIVE",
                "2026-12-01",
                "2027-01-01",
                true,
                false,
                false,
                false,
                30,
                Map.of(
                        "displayName", displayName,
                        "monthlyShootPhotos", shoots,
                        "monthlyAiAnalyses", ai
                ),
                "seller@store.in",
                0,
                null,
                null,
                null,
                null,
                true
        );
    }

    private static SubscriptionStatusResponse expiredStatus(String plan) {
        return new SubscriptionStatusResponse(
                plan,
                "EXPIRED",
                "EXPIRED",
                "2026-11-01",
                "2026-12-01",
                false,
                true,
                false,
                false,
                0,
                Map.of("monthlyShootPhotos", 1, "monthlyAiAnalyses", 5),
                "seller@store.in",
                0,
                null,
                null,
                null,
                null,
                true
        );
    }
}
