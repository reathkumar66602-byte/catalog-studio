package com.catalogstudio.wholesale.dto;

import java.util.List;

public record StoreVaultSetupResponse(
        String vaultKey,
        String warning,
        List<String> recoveryCodes) {}
