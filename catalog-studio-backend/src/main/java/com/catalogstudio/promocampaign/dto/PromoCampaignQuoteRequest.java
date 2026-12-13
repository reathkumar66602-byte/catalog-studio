package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PromoCampaignQuoteRequest(
        @NotEmpty List<String> channels,
        @NotBlank String audienceBand,
        @NotNull @Min(1) @Max(52) Integer recurrenceCount,
        @NotBlank String intervalClass,
        /** Required when audienceBand is CUSTOM — number of people to bill for. */
        @Min(1) @Max(1_000_000) Integer recipientLimit
) {}
