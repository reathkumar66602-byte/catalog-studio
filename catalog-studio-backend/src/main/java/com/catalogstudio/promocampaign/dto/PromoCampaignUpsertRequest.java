package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record PromoCampaignUpsertRequest(
        @NotBlank String kind,
        @NotBlank @Size(max = 4000) String description,
        @NotEmpty List<String> channels,
        @NotBlank String audienceBand,
        @NotNull @Min(1) @Max(52) Integer recurrenceCount,
        @NotBlank String intervalClass,
        Boolean submit,
        @Size(max = 200) String name,
        @Size(max = 120) String objective,
        @Size(max = 240) String promotionalTitle,
        @Size(max = 500) String shortDescription,
        /** CONTENT or LINK when SMS is selected. */
        @Size(max = 16) String smsTemplateShape,
        /** Short DLT greeting slot (max 30) for CONTENT SMS. */
        /** Product name for DLT wholesale slot (max 30 alphanumeric). */
        @Size(max = 30) String smsGreeting,
        @Size(max = 1000) String landingPageUrl,
        @Size(max = 120) String ctaText,
        @Size(max = 64) String timezone,
        Instant startAt,
        Instant endAt,
        Integer priority,
        @Size(max = 80) String couponCode,
        String discountDetails,
        @Min(1) Integer recipientLimit,
        String registrationSort,
        Instant registeredFrom,
        Instant registeredTo,
        Instant midJoinDate,
        String interestMatchMode,
        List<String> accountTypes,
        List<String> states,
        List<String> cities,
        List<String> countries,
        List<Long> interestIds,
        /** FILTER (default) or SELECTED — pick exact people by id. */
        String audienceMode,
        /** Explicit recipients when audienceMode=SELECTED (max 2000). */
        List<Long> targetUserIds
) {}
