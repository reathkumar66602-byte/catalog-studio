package com.catalogstudio.wholesale.dto;

import java.time.Instant;
import java.util.UUID;

public record OrderTimelineItem(
        UUID id,
        String fromStatus,
        String toStatus,
        String actorRole,
        String note,
        Instant at
) {}
