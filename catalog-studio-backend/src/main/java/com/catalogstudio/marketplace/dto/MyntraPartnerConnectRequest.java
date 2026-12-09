package com.catalogstudio.marketplace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MyntraPartnerConnectRequest(
        @Size(max = 120) String accountLabel,
        @NotBlank @Size(max = 120) String merchantId,
        @NotBlank @Size(max = 256) String secretKey,
        @Size(max = 120) String warehouseId,
        @Size(max = 255) String apiBaseUrl
) {}
