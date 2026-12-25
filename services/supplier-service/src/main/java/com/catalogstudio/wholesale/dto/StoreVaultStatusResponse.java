package com.catalogstudio.wholesale.dto;

public record StoreVaultStatusResponse(
        boolean hasStore,
        boolean owner,
        boolean vaultStarted,
        boolean sealingEnabled,
        boolean unlocked,
        long sealedBills,
        long pendingPlaintextBills,
        boolean numericTotalsCleared,
        String proofHint) {}
