package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PromoCampaignRateCardUpdateRequest(
        @NotNull @DecimalMin("0.00") BigDecimal platformCostInr,
        Boolean active
) {}
