package com.catalogstudio.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record MobileOtpVerifyRequest(
        @NotNull UUID challengeId,
        @NotBlank @Size(min = 4, max = 8) String otp
) {}
