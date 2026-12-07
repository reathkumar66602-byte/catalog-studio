package com.catalogstudio.marketplace.dto;

public record AmazonOAuthStartResponse(
        boolean oauthReady,
        String authorizeUrl,
        String message
) {}
