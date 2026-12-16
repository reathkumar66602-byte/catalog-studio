package com.catalogstudio.integrations.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ThirdPartyIntegrationDto(
        String serviceKey,
        String displayName,
        String vendor,
        String category,
        String description,
        List<IntegrationMenuFeatureDto> menuFeatures,
        List<String> microservices,
        String portalUrl,
        String docsUrl,
        boolean runtimeConfigured,
        String runtimeDetail,
        BigDecimal walletBalance,
        String walletCurrency,
        BigDecimal warningThreshold,
        BigDecimal criticalThreshold,
        /** OK | WARNING | CRITICAL | UNKNOWN — two-level prepaid balance alerts. */
        String balanceAlert,
        LocalDate subscriptionEndsOn,
        Long daysUntilSubscriptionEnd,
        /** OK | EXPIRING_SOON | EXPIRED | UNKNOWN */
        String subscriptionAlert,
        String notes,
        Instant lastReviewedAt,
        Instant updatedAt
) {}
