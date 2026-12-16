package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;

public record AudiencePreviewRequest(
        String audienceBand,
        @Min(1) Integer recipientLimit,
        List<String> accountTypes,
        Instant registeredFrom,
        Instant registeredTo,
        String registrationSort,
        Instant midJoinDate,
        List<String> states,
        List<String> cities,
        List<String> countries,
        List<Long> interestIds,
        String interestMatchMode,
        List<String> channels,
        String audienceMode,
        List<Long> targetUserIds
) {}
