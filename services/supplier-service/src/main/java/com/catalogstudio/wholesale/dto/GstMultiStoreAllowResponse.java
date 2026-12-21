package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record GstMultiStoreAllowResponse(
        String gstin,
        String note,
        long storeCount,
        Long createdBy,
        Instant createdAt
) {}
