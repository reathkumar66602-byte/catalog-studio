package com.catalogstudio.integrations.dto;

import java.time.Instant;
import java.util.List;

public record ThirdPartyIntegrationsDashboardDto(
        Instant generatedAt,
        int totalServices,
        int configuredCount,
        int balanceWarningCount,
        int balanceCriticalCount,
        int subscriptionExpiringCount,
        int subscriptionExpiredCount,
        List<ThirdPartyIntegrationDto> services
) {}
