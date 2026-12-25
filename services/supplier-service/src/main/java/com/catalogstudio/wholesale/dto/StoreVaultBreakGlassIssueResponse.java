package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record StoreVaultBreakGlassIssueResponse(
        String grantCode,
        Instant expiresAt,
        String warning) {}
