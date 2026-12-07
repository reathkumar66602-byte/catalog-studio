package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PromoCampaignChangesRequest(
        @NotBlank @Size(max = 4000) String comment
) {}
