package com.catalogstudio.wholesale.dto;

public record StoreSeatQuotaResponse(
        long storeNumber,
        String storeName,
        String storeEmail,
        int staffSeatLimit,
        long staffUsed,
        int staffRemaining,
        StoreSeatRequestResponse openRequest
) {}
