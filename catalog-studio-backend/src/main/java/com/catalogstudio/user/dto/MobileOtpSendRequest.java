package com.catalogstudio.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MobileOtpSendRequest(
        @NotBlank @Size(max = 20) String mobile,
        /** SMS or WHATSAPP */
        @NotBlank @Pattern(regexp = "SMS|WHATSAPP", message = "channel must be SMS or WHATSAPP")
        String channel
) {}
