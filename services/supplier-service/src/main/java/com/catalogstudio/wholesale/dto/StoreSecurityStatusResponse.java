package com.catalogstudio.wholesale.dto;

public record StoreSecurityStatusResponse(
        boolean hasStore,
        boolean panSaved,
        boolean panEncrypted,
        boolean bankSaved,
        boolean bankEncrypted,
        String bankAccountMasked,
        boolean dedicatedDataKey,
        boolean quantitiesEncrypted,
        boolean gstTotalsEncrypted,
        String passwordStorage,
        boolean vaultSealingEnabled,
        boolean vaultUnlocked,
        long sealedBills) {}
