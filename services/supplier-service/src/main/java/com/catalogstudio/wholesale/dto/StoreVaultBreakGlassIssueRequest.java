package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StoreVaultBreakGlassIssueRequest(
        @NotBlank @Size(min = 16, max = 120) String vaultKey,
        @Size(max = 80) String ticketRef,
        @Min(1) @Max(2) Integer hours) {}
