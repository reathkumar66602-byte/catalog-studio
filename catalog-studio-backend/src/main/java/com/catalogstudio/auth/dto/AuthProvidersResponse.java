package com.catalogstudio.auth.dto;

public record AuthProvidersResponse(
        boolean googleEnabled,
        String googleClientId
) {}
