package com.catalogstudio.subscription.service;

import com.catalogstudio.analysis.repository.ProductAnalysisRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.shoot.entity.ProductShoot;
import com.catalogstudio.shoot.repository.ProductShootRepository;
import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enforces monthly AI photo-shoot and product-analysis quotas defined on the seller's active subscription plan.
 * Uses transaction-scoped PostgreSQL advisory locks + in-flight PENDING accounting so concurrent tabs cannot
 * bypass plan caps while failed AI runs never penalize the seller's quota.
 */
@Service
@RequiredArgsConstructor
public class PlanQuotaService {

    private static final Duration IN_FLIGHT_WINDOW = Duration.ofMinutes(10);
    private static final long SHOOT_LOCK_NAMESPACE = 0x53484F4F54000000L; // "SHOOT"
    private static final long AI_LOCK_NAMESPACE = 0x4149414E41000000L;    // "AIANA"
    private static final int DEFAULT_SHOOT_LIMIT = 1;
    private static final int DEFAULT_AI_LIMIT = 5;

    private final SubscriptionAccessService accessService;
    private final ProductShootRepository shootRepository;
    private final ProductAnalysisRepository analysisRepository;
    private final UserRepository userRepository;

    public record QuotaSnapshot(
            String plan,
            boolean accessEntitled,
            boolean unlimited,
            long shootPhotosUsed,
            int shootPhotosLimit,
            long shootPhotosRemaining,
            long aiAnalysesUsed,
            int aiAnalysesLimit,
            long aiAnalysesRemaining,
            Instant resetsAt
    ) {}

    @Transactional(readOnly = true)
    public QuotaSnapshot snapshot(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
        return snapshot(user);
    }

    @Transactional(readOnly = true)
    public QuotaSnapshot snapshot(User user) {
        Instant now = Instant.now();
        Instant monthStart = monthStartUtc(now);
        Instant resetsAt = nextMonthStartUtc(now);
        Instant pendingCutoff = now.minus(IN_FLIGHT_WINDOW);
        SubscriptionStatusResponse access = accessService.statusOf(user);

        long shootUsed = shootRepository.countUsedShootPhotosSince(user.getId(), monthStart, pendingCutoff);
        long aiUsed = analysisRepository.countUsedAnalysesSince(user.getId(), monthStart, pendingCutoff);

        if (user.isStaff()) {
            return new QuotaSnapshot(
                    access.plan(),
                    true,
                    true,
                    shootUsed,
                    0,
                    Long.MAX_VALUE,
                    aiUsed,
                    0,
                    Long.MAX_VALUE,
                    resetsAt
            );
        }

        if (!access.accessEntitled()) {
            return new QuotaSnapshot(
                    access.plan(),
                    false,
                    false,
                    shootUsed,
                    0,
                    0,
                    aiUsed,
                    0,
                    0,
                    resetsAt
            );
        }

        int shootLimit = intFeature(access.features(), "monthlyShootPhotos", DEFAULT_SHOOT_LIMIT);
        int aiLimit = intFeature(access.features(), "monthlyAiAnalyses", DEFAULT_AI_LIMIT);
        return new QuotaSnapshot(
                access.plan(),
                true,
                false,
                shootUsed,
                shootLimit,
                Math.max(0L, shootLimit - shootUsed),
                aiUsed,
                aiLimit,
                Math.max(0L, aiLimit - aiUsed),
                resetsAt
        );
    }

    /**
     * Fast pre-check before saving uploaded multipart files to storage.
     */
    @Transactional(readOnly = true)
    public void precheckShootQuota(User user, int requestedPhotos) {
        if (user.isStaff()) {
            return;
        }
        int requested = Math.max(1, requestedPhotos);
        SubscriptionStatusResponse access = accessService.statusOf(user);
        requireEntitled(access);
        int limit = intFeature(access.features(), "monthlyShootPhotos", DEFAULT_SHOOT_LIMIT);
        Instant now = Instant.now();
        long used = shootRepository.countUsedShootPhotosSince(
                user.getId(), monthStartUtc(now), now.minus(IN_FLIGHT_WINDOW));
        assertShootWithinLimit(access.plan(), used, limit, requested);
    }

    /**
     * Atomically verifies monthly shoot photo quota under a per-user advisory lock and persists
     * the PENDING {@link ProductShoot} row with {@code plannedPhotos}. Commits immediately so
     * no DB lock or transaction is held during the slow OpenAI HTTP image-generation call.
     */
    @Transactional
    public ProductShoot reserveShoot(
            User user,
            String mode,
            String modelAge,
            boolean marketplace,
            boolean trialLimited,
            int requestedPhotos
    ) {
        int requested = Math.max(1, requestedPhotos);
        if (!user.isStaff()) {
            shootRepository.acquireQuotaLock(SHOOT_LOCK_NAMESPACE ^ user.getId());
            SubscriptionStatusResponse access = accessService.statusOf(user);
            requireEntitled(access);
            int limit = intFeature(access.features(), "monthlyShootPhotos", DEFAULT_SHOOT_LIMIT);
            Instant now = Instant.now();
            long used = shootRepository.countUsedShootPhotosSince(
                    user.getId(), monthStartUtc(now), now.minus(IN_FLIGHT_WINDOW));
            assertShootWithinLimit(access.plan(), used, limit, requested);
        }
        return shootRepository.save(ProductShoot.builder()
                .user(user)
                .mode(mode)
                .modelAge(modelAge)
                .marketplace(marketplace)
                .trialLimited(trialLimited)
                .plannedPhotos(requested)
                .status("PENDING")
                .build());
    }

    /**
     * Verifies active entitlement and monthly AI product-analysis quota under a per-user advisory lock.
     * Protects dashboard upload, shoot-to-analyze, and Chrome extension analysis paths uniformly.
     */
    @Transactional
    public void assertAndLockAiAnalysisQuota(User user) {
        if (user.isStaff()) {
            return;
        }
        shootRepository.acquireQuotaLock(AI_LOCK_NAMESPACE ^ user.getId());
        SubscriptionStatusResponse access = accessService.statusOf(user);
        requireEntitled(access);
        int limit = intFeature(access.features(), "monthlyAiAnalyses", DEFAULT_AI_LIMIT);
        Instant now = Instant.now();
        long used = analysisRepository.countUsedAnalysesSince(
                user.getId(), monthStartUtc(now), now.minus(IN_FLIGHT_WINDOW));
        if (limit <= 0 || used >= limit) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Monthly AI analysis limit reached (" + used + "/" + limit + " used on your "
                            + planDisplay(access) + " plan). Upgrade under Account → Subscription to continue.");
        }
    }

    public static Instant monthStartUtc(Instant now) {
        return LocalDate.ofInstant(now, ZoneOffset.UTC)
                .withDayOfMonth(1)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);
    }

    public static Instant nextMonthStartUtc(Instant now) {
        return LocalDate.ofInstant(now, ZoneOffset.UTC)
                .withDayOfMonth(1)
                .plusMonths(1)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);
    }

    public static Instant pendingCutoff(Instant now) {
        return now.minus(IN_FLIGHT_WINDOW);
    }

    private void requireEntitled(SubscriptionStatusResponse access) {
        if (!access.accessEntitled()) {
            String msg = access.awaitingFirstPlan()
                    ? "Choose a plan and complete payment to unlock AI tools."
                    : "Your plan has expired. Recharge under Account → Subscription to continue.";
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, msg);
        }
    }

    private void assertShootWithinLimit(String planName, long used, int limit, int requested) {
        long remaining = Math.max(0L, limit - used);
        if (limit <= 0 || remaining == 0) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Monthly AI shoot photo limit reached (" + used + "/" + limit + " used on your "
                            + (planName == null ? "current" : planName)
                            + " plan). Upgrade under Account → Subscription to generate more photos.");
        }
        if (requested > remaining) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "This shoot needs " + requested + " photos, but you have " + remaining
                            + " shoot photo" + (remaining == 1 ? "" : "s") + " left this month ("
                            + used + "/" + limit + " used on your "
                            + (planName == null ? "current" : planName)
                            + " plan). Choose fewer angles or upgrade under Account → Subscription.");
        }
    }

    private static int intFeature(Map<String, Object> features, String key, int fallback) {
        if (features == null) {
            return fallback;
        }
        Object raw = features.get(key);
        if (raw instanceof Number number) {
            return Math.max(0, number.intValue());
        }
        if (raw instanceof String text && !text.isBlank()) {
            try {
                return Math.max(0, Integer.parseInt(text.trim()));
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static String planDisplay(SubscriptionStatusResponse access) {
        if (access.features() != null) {
            Object display = access.features().get("displayName");
            if (display != null && !display.toString().isBlank()) {
                return display.toString().trim();
            }
        }
        return access.plan() == null ? "current" : access.plan();
    }
}
