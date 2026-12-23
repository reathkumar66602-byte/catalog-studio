package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record GstMultiStoreAllowResponse(
        String gstin,
        String note,
        int maxStoreCount,
        long storeCount,
        Long createdBy,
        Instant createdAt,
        Long updatedBy,
        Instant updatedAt
) {}
