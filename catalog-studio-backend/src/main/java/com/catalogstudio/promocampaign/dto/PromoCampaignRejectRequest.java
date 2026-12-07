package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PromoCampaignRejectRequest(
        @NotBlank @Size(max = 2000) String reason
) {}
