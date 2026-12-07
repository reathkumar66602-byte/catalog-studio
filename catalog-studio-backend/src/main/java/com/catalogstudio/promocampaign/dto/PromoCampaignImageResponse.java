package com.catalogstudio.promocampaign.dto;

import java.util.UUID;

public record PromoCampaignImageResponse(
        UUID id,
        String url,
        String contentType,
        String originalName,
        int sortOrder
) {}
