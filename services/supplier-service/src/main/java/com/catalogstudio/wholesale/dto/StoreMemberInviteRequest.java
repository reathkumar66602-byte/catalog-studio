package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StoreMemberInviteRequest(
        @NotBlank @Email String email,
        @NotNull String role
) {}
