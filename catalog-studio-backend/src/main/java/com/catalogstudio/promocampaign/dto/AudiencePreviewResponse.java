package com.catalogstudio.promocampaign.dto;

import java.util.Map;

public record AudiencePreviewResponse(
        long requested,
        long eligible,
        long uniqueCount,
        Map<String, Long> exclusionsSummary,
        Map<Long, Long> byInterest,
        AudiencePreviewRequest filters
) {}
