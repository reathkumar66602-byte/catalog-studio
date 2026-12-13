package com.catalogstudio.extension.dto;

import jakarta.validation.constraints.NotBlank;

public record MeeshoSessionSyncRequest(
        @NotBlank String cookieHeader,
        String accessToken,
        String email
) {}
