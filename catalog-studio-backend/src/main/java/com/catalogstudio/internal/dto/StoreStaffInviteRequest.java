package com.catalogstudio.internal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record StoreStaffInviteRequest(
        @NotBlank @Email String email,
        @NotBlank String storeName,
        @NotBlank String roleLabel,
        String invitedByName
) {}
