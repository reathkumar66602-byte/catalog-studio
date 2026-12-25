package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreVaultRecoverRequest(
        @NotBlank @Size(min = 8, max = 80) String recoveryCode) {}
