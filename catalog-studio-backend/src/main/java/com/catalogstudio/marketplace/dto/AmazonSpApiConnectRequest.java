package com.catalogstudio.marketplace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Amazon Selling Partner API (SP-API) LWA credentials from SPP / Develop Apps.
 */
public record AmazonSpApiConnectRequest(
        @NotBlank @Size(max = 200) String clientId,
        @NotBlank @Size(max = 200) String clientSecret,
        @NotBlank @Size(max = 800) String refreshToken,
        @Size(max = 40) String marketplaceId,
        @Size(max = 80) String sellerId,
        @Size(max = 120) String accountLabel,
        Boolean sandbox
) {}
