package com.catalogstudio.wholesale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoreSeatRequestResponse(
        UUID id,
        long storeNumber,
        String storeName,
        String storeEmail,
        Long ownerUserId,
        String ownerEmail,
        int extraSeats,
        String note,
        String status,
        String adminNote,
        BigDecimal amountInr,
        String paymentOrderId,
        Instant paymentExpiresAt,
        Instant contactedAt,
        Instant paidAt,
        Instant fulfilledAt,
        Instant createdAt
) {}
