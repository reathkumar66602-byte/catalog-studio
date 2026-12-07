package com.catalogstudio.promocampaign.messaging;

import java.util.List;
import java.util.UUID;

/**
 * One dispatch batch for a campaign wave. Workers must process idempotently
 * using delivery-log keys {@code scheduleId:userId:channel}.
 */
public record CampaignWaveBatchMessage(
        UUID requestId,
        UUID scheduleId,
        int waveIndex,
        int batchIndex,
        boolean finalBatch,
        List<Long> userIds,
        int attempt
) {}
