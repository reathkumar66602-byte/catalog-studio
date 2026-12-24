package com.catalogstudio.tips.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.subscription.service.SubscriptionAccessService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TutorialAccessServiceTest {

    @Mock UserRepository userRepository;
    @Mock SubscriptionAccessService subscriptionAccessService;

    TutorialAccessService service;
    User seller;

    @BeforeEach
    void setUp() {
        service = new TutorialAccessService(userRepository, subscriptionAccessService);
        seller = User.builder()
                .id(3L)
                .uuid(UUID.randomUUID())
                .name("Seller")
                .email("seller@test.com")
                .passwordHash("x")
                .role(User.Role.SELLER)
                .status(User.UserStatus.ACTIVE)
                .build();
    }

    @Test
    void staffAlwaysAllowed() {
        User admin = User.builder()
                .id(1L)
                .uuid(UUID.randomUUID())
                .name("Admin")
                .email("admin@test.com")
                .passwordHash("x")
                .role(User.Role.ADMIN)
                .status(User.UserStatus.ACTIVE)
                .build();
        assertTrue(service.hasTutorialAccess(admin));
    }

    @Test
    void tutorialPlanGrantedWhenEntitled() {
        when(subscriptionAccessService.statusOf(seller)).thenReturn(status("TUTORIAL_MONTHLY", true, false, Map.of()));
        assertTrue(service.hasTutorialAccess(seller));
    }

    @Test
    void catalogPlanWithTutorialsFeatureGranted() {
        when(subscriptionAccessService.statusOf(seller))
                .thenReturn(status("PRO", true, false, Map.of("ecommerceTutorials", true)));
        assertTrue(service.hasTutorialAccess(seller));
    }

    @Test
    void catalogPlanWithoutTutorialsFeatureDenied() {
        when(subscriptionAccessService.statusOf(seller)).thenReturn(status("PRO", true, false, Map.of()));
        assertFalse(service.hasTutorialAccess(seller));
    }

    @Test
    void basicTrialWithFeatureGranted() {
        when(subscriptionAccessService.statusOf(seller))
                .thenReturn(status("BASIC", true, true, Map.of("ecommerceTutorials", true)));
        assertTrue(service.hasTutorialAccess(seller));
    }

    @Test
    void expiredPlanDeniedEvenWithFeature() {
        when(subscriptionAccessService.statusOf(seller))
                .thenReturn(status("PRO", false, false, Map.of("ecommerceTutorials", true)));
        assertFalse(service.hasTutorialAccess(seller));
    }

    private static SubscriptionStatusResponse status(
            String plan, boolean entitled, boolean trialActive, Map<String, Object> features) {
        return new SubscriptionStatusResponse(
                plan,
                entitled ? (trialActive ? "TRIAL" : "ACTIVE") : "EXPIRED",
                entitled ? (trialActive ? "TRIAL" : "ACTIVE") : "EXPIRED",
                "",
                "",
                entitled,
                !entitled,
                false,
                trialActive,
                0,
                features,
                "seller@test.com",
                0,
                null,
                null,
                null,
                null,
                entitled);
    }
}
