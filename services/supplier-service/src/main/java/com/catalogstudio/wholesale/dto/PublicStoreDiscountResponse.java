package com.catalogstudio.wholesale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PublicStoreDiscountResponse(
        UUID couponId,
        UUID storeId,
        String storeName,
        String storeSlug,
        String code,
        String discountType,
        BigDecimal discountValue,
        BigDecimal minOrder,
        BigDecimal maxDiscount,
        boolean oneTimePerBuyer,
        Instant endsAt
) {}
