package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreVaultKeyRequest(
        @NotBlank @Size(min = 16, max = 120) String vaultKey) {}
