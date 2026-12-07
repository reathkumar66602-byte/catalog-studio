package com.catalogstudio.wholesale.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpIssueResponse(UUID challengeId, Instant expiresAt, String emailMasked) {}
