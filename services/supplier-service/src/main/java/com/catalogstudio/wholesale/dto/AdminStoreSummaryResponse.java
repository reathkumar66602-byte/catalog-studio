package com.catalogstudio.wholesale.dto;

import java.util.List;
import java.util.UUID;

public record AdminStoreSummaryResponse(
        long storeNumber,
        UUID id,
        String storeName,
        String storeEmail,
        String gstin,
        String status,
        Long ownerUserId,
        String ownerEmail,
        String ownerName,
        int staffSeatLimit,
        long staffUsed,
        List<StoreMemberResponse> users
) {}
