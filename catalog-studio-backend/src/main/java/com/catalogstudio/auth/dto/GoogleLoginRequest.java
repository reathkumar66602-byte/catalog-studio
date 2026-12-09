package com.catalogstudio.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @NotBlank(message = "Google ID token is required")
        String idToken,
        boolean rememberDevice,
        String deviceName,
        @Size(max = 40) String referralCode
) {}
