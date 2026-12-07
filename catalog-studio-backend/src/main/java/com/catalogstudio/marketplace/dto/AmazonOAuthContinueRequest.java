package com.catalogstudio.marketplace.dto;

import jakarta.validation.constraints.NotBlank;

public record AmazonOAuthContinueRequest(
        @NotBlank String amazonCallbackUri,
        @NotBlank String amazonState,
        String sellingPartnerId,
        String version
) {}
