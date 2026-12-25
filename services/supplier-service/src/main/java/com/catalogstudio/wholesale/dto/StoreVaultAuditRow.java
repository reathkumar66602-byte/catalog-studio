package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record StoreVaultAuditRow(
        String action,
        Long actorUserId,
        String actorRole,
        String detail,
        Instant createdAt) {}
