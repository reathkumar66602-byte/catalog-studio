package com.catalogstudio.user.dto;

public record AccountSecurityStatusResponse(
        String passwordStorage,
        boolean passwordReversible,
        boolean dedicatedDataKey,
        boolean secretManagerEnabled,
        int marketplaceConnections,
        int marketplaceSecretsProtected,
        String explainPath) {}
