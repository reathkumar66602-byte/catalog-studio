package com.catalogstudio.promocampaign.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PromoCampaignRateCardResponse(
        UUID id,
        String channel,
        String audienceBand,
        int recurrenceCount,
        String intervalClass,
        BigDecimal platformCostInr,
        boolean active,
        String versionLabel
) {}
