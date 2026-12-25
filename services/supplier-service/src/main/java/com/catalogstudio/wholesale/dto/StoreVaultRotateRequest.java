package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreVaultRotateRequest(
        @NotBlank @Size(min = 16, max = 120) String currentKey,
        @Size(max = 120) String newKey) {}
