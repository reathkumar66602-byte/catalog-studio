package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreVaultConfirmRequest(
        @NotBlank @Size(min = 16, max = 120) String vaultKey,
        @AssertTrue(message = "Confirm that the store bill key and recovery codes are saved offline.")
        Boolean savedAcknowledged) {}
