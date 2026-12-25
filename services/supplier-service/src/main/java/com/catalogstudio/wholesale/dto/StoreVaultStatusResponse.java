package com.catalogstudio.wholesale.dto;

import java.time.Instant;

public record StoreVaultStatusResponse(
        boolean hasStore,
        boolean owner,
        boolean vaultStarted,
        boolean sealingEnabled,
        boolean unlocked,
        long sealedBills,
        long pendingPlaintextBills,
        boolean numericTotalsCleared,
        String proofHint,
        long recoveryCodesRemaining,
        boolean rotationRequired,
        String rotationReason,
        boolean breakGlassActive,
        Instant breakGlassExpiresAt,
        boolean sharedUnlockCache) {}
