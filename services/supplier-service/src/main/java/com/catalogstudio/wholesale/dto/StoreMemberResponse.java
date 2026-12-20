package com.catalogstudio.wholesale.dto;

import java.time.Instant;
import java.util.UUID;

public record StoreMemberResponse(
        UUID id,
        Long userId,
        String email,
        String name,
        String role,
        String status,
        Instant invitedAt,
        Instant activatedAt
) {}
