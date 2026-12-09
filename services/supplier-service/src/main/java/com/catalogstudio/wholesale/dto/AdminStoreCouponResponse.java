package com.catalogstudio.wholesale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminStoreCouponResponse(
        UUID id,
        UUID storeId,
        String storeName,
        String storeSlug,
        String code,
        String discountType,
        BigDecimal discountValue,
        BigDecimal minOrder,
        BigDecimal maxDiscount,
        Integer usageLimit,
        int usedCount,
        boolean active,
        boolean oneTimePerBuyer,
        String approvalStatus,
        String rejectionReason,
        Instant reviewedAt,
        Instant startsAt,
        Instant endsAt,
        Instant createdAt
) {}
