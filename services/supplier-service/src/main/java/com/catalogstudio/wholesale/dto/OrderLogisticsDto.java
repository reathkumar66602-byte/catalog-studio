package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record OrderLogisticsDto(
        String courierName,
        String trackingNumber,
        String trackingUrl,
        Instant at
) {}
