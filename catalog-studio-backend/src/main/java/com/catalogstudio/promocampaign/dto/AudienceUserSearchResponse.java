package com.catalogstudio.promocampaign.dto;

import java.util.List;
import java.util.UUID;

public record AudienceUserSearchResponse(
        List<Hit> content,
        int page,
        int size,
        long totalElements
) {
    public record Hit(
            Long id,
            UUID uuid,
            String name,
            String email,
            String mobile,
            String role
    ) {}
}
