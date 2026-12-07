package com.catalogstudio.promocampaign.dto;

import java.math.BigDecimal;
import java.util.Map;

public record PromoCampaignAnalyticsResponse(
        long totalCampaigns,
        long draftCampaigns,
        long pendingApproval,
        long runningCampaigns,
        long completedCampaigns,
        long failedCampaigns,
        BigDecimal totalSpendInr,
        long recipientsTargeted,
        long recipientsSent,
        long recipientsFailed,
        long recipientsPartial,
        long deliveryAccepted,
        long deliveryFailed,
        Map<String, Long> campaignsByStatus,
        Map<String, Long> deliveriesByChannel
) {}
