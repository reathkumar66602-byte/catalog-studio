package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Encrypts store PAN, bank account, and refund account with the store DEK.
 * Plaintext legacy values are returned as-is so bills and bank OTP keep working during rollout.
 */
@Component
@RequiredArgsConstructor
public class StoreFieldCrypto {

    private static final String PREFIX = "enc:v2:s";
    private static final String PLATFORM_PREFIX = "enc:v2:p:";

    private static volatile StoreFieldCrypto INSTANCE;

    private final StoreDataKeyService keys;

    @PostConstruct
    void register() {
        INSTANCE = this;
    }

    public static boolean encrypted(String stored) {
        return stored != null && (stored.startsWith(PREFIX) || stored.startsWith(PLATFORM_PREFIX));
    }

    public static String reveal(Long storeId, String stored) {
        if (INSTANCE == null) {
            return stored;
        }
        return INSTANCE.revealValue(storeId, stored);
    }

    public static String protect(Long storeId, String plainOrStored) {
        if (INSTANCE == null) {
            return plainOrStored;
        }
        return INSTANCE.protectValue(storeId, plainOrStored);
    }

    public String revealValue(Long storeId, String stored) {
        if (!StringUtils.hasText(stored) || !encrypted(stored)) {
            return stored;
        }
        try {
            if (stored.startsWith(PLATFORM_PREFIX)) {
                String payload = stored.substring(PLATFORM_PREFIX.length());
                try {
                    return AesGcm.decryptFromBase64(DataKek.primaryKey(), payload);
                } catch (RuntimeException primaryFailed) {
                    if (DataKek.dedicatedKeyConfigured()) {
                        return AesGcm.decryptFromBase64(DataKek.legacyMarketplaceKey(), payload);
                    }
                    throw primaryFailed;
                }
            }
            String rest = stored.substring(PREFIX.length());
            int split = rest.indexOf(':');
            long id = split > 0 ? Long.parseLong(rest.substring(0, split)) : storeId;
            String payload = split > 0 ? rest.substring(split + 1) : rest;
            return AesGcm.decryptFromBase64(keys.dekFor(id), payload);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Unable to read protected store field", ex);
        }
    }

    public String protectValue(Long storeId, String plainOrStored) {
        if (!StringUtils.hasText(plainOrStored) || encrypted(plainOrStored)) {
            return plainOrStored;
        }
        if (storeId == null) {
            return PLATFORM_PREFIX + AesGcm.encryptToBase64(DataKek.primaryKey(), plainOrStored);
        }
        return PREFIX + storeId + ":" + AesGcm.encryptToBase64(keys.dekFor(storeId), plainOrStored);
    }
}
