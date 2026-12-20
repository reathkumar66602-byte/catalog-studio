package com.catalogstudio.cloudcost.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record GcpCloudPaymentRequest(
        @NotNull LocalDate paidOn,
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        @Size(max = 40) String method,
        @Size(max = 120) String reference,
        @Size(max = 2000) String notes
) {}
