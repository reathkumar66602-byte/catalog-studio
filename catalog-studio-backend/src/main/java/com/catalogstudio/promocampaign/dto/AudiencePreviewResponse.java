package com.catalogstudio.promocampaign.dto;

import java.util.Map;

public record AudiencePreviewResponse(
        long requested,
        long eligible,
        long preferredMatched,
        long randomFill,
        long uniqueCount,
        Map<String, Long> exclusionsSummary,
        Map<Long, Long> byInterest,
        String note,
        AudiencePreviewRequest filters
) {}
