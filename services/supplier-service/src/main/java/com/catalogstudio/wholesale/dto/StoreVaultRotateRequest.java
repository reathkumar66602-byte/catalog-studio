package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Size;

public record StoreVaultRotateRequest(
        @Size(max = 120) String currentKey,
        @Size(max = 120) String newKey) {}
