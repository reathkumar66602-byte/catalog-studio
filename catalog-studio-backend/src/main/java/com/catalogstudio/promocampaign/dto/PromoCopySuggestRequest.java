package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Size;

/**
 * Rough seller draft for Email/WhatsApp copy. SMS is out of scope (DLT-fixed).
 */
public record PromoCopySuggestRequest(
        @Size(max = 64) String kind,
        @Size(max = 240) String draftTitle,
        @Size(max = 4000) String draftDescription,
        @Size(max = 120) String ctaText,
        @Size(max = 500) String landingPageUrl,
        Boolean hasImage,
        Boolean hasLink
) {}
