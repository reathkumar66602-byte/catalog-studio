package com.catalogstudio.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record ExpiringSubscriptionRow(
        UUID id,
        String name,
        String email,
        String mobile,
        String plan,
        String billingCycle,
        String endDate,
        long daysLeft,
        boolean storeOwner,
        String category,
        Instant lastNotifiedAt
) {}
