package com.catalogstudio.referral.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RewardCouponResponse(
        UUID id,
        String code,
        String discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscount,
        String status,
        String usedPaymentType,
        String usedReference,
        BigDecimal discountApplied,
        Instant usedAt,
        Instant expiresAt,
        Instant createdAt
) {}
