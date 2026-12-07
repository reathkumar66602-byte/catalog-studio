package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DispatchOrderRequest(
        @NotBlank @Size(max = 120) String courierName,
        @NotBlank @Size(max = 120) String trackingNumber,
        @Size(max = 500) String trackingUrl
) {}
