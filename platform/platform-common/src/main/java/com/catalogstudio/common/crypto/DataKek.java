package com.catalogstudio.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Platform data key-encryption key. Prefers {@code DATA_ENCRYPTION_KEY} so marketplace
 * and store secrets are no longer derived from {@code JWT_SECRET}. When the dedicated
 * key is unset, falls back to the historical JWT-derived key so existing ciphertext
 * and a first production rollout keep working.
 */
public final class DataKek {

    private static final String DEV_JWT = "change-this-to-a-256-bit-secret-key-for-catalog-studio-dev-only";

    private DataKek() {}

    public static boolean dedicatedKeyConfigured() {
        String dedicated = firstNonBlank(System.getProperty("DATA_ENCRYPTION_KEY"), System.getenv("DATA_ENCRYPTION_KEY"));
        return dedicated != null && dedicated.length() >= 16;
    }

    public static byte[] primaryKey() {
        if (dedicatedKeyConfigured()) {
            String dedicated = firstNonBlank(System.getProperty("DATA_ENCRYPTION_KEY"), System.getenv("DATA_ENCRYPTION_KEY"));
            return sha256("catalog-studio-data-kek|" + dedicated);
        }
        return legacyMarketplaceKey();
    }

    /** Historical marketplace key derived from JWT_SECRET. Used only to read old enc:v1 values. */
    public static byte[] legacyMarketplaceKey() {
        String jwt = firstNonBlank(
                System.getProperty("JWT_SECRET"),
                System.getenv("JWT_SECRET"),
                System.getProperty("catalogstudio.jwt.secret"),
                DEV_JWT);
        return sha256("catalog-studio-marketplace-creds|" + jwt);
    }

    public static byte[] sha256(String material) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(material.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to derive data key", ex);
        }
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
