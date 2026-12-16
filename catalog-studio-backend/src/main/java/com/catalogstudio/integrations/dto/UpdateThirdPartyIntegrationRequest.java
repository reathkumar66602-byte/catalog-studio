package com.catalogstudio.integrations.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateThirdPartyIntegrationRequest(
        BigDecimal walletBalance,
        BigDecimal warningThreshold,
        BigDecimal criticalThreshold,
        LocalDate subscriptionEndsOn,
        String notes,
        String portalUrl
) {}
