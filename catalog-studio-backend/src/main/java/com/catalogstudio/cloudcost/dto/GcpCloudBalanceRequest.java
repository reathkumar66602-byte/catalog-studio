package com.catalogstudio.cloudcost.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record GcpCloudBalanceRequest(
        @NotNull BigDecimal remainingBalance,
        LocalDate asOf,
        @Size(max = 2000) String notes
) {}
