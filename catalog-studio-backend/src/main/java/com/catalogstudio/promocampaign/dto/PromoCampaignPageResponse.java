package com.catalogstudio.promocampaign.dto;

import java.util.List;

public record PromoCampaignPageResponse(
        List<PromoCampaignResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
