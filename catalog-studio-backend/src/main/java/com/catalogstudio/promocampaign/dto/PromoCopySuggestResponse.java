package com.catalogstudio.promocampaign.dto;

import java.util.List;

public record PromoCopySuggestResponse(
        List<Suggestion> suggestions,
        String source,
        String note
) {
    public record Suggestion(
            String title,
            String description,
            String ctaText
    ) {}
}
