package com.catalogstudio.interest.dto;

import java.util.List;
import java.util.UUID;

public record InterestCategoryResponse(
        Long id,
        UUID uuid,
        String code,
        String name,
        int sortOrder,
        List<InterestCategoryResponse> children
) {}
