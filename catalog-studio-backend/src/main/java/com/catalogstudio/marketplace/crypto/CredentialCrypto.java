package com.catalogstudio.marketplace.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.config.CatalogStudioProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Marketplace secrets at rest.
 * Writes use a per-seller DEK ({@code enc:v2:}). Reads still accept plaintext and
 * historical {@code enc:v1:} values encrypted with the JWT-derived key or the data KEK.
 */
@Component
public class CredentialCrypto {

    private static final String PREFIX_V1 = "enc:v1:";
    private static final String PREFIX_V2 = "enc:v2:";

    private final SellerDataKeyService sellerKeys;

    public CredentialCrypto(CatalogStudioProperties properties) {
        this(properties, null);
    }

    @Autowired
    public CredentialCrypto(CatalogStudioProperties properties, SellerDataKeyService sellerKeys) {
        this.sellerKeys = sellerKeys;
        // Touch JWT so a misconfigured properties object still fails fast in tests that pass it.
        if (properties != null && properties.jwt() != null && properties.jwt().secret() != null) {
            System.setProperty("catalogstudio.jwt.secret", properties.jwt().secret());
        }
    }

    public String encrypt(String plain) {
        return encryptWithKey(DataKek.primaryKey(), PREFIX_V1, plain);
    }

    public String encryptForSeller(Long userId, String plain) {
        if (!StringUtils.hasText(plain)) {
            return plain;
        }
        if (plain.startsWith(PREFIX_V1) || plain.startsWith(PREFIX_V2)) {
            return plain;
        }
        if (userId == null || sellerKeys == null) {
            return encrypt(plain);
        }
        String body = AesGcm.encryptToBase64(sellerKeys.dekFor(userId), plain);
        return PREFIX_V2 + userId + ":" + body;
    }

    public String decrypt(String stored) {
        if (!StringUtils.hasText(stored)) {
            return stored;
        }
        if (stored.startsWith(PREFIX_V2)) {
            return decryptV2(stored);
        }
        if (!stored.startsWith(PREFIX_V1)) {
            return stored;
        }
        String payload = stored.substring(PREFIX_V1.length());
        try {
            return AesGcm.decryptFromBase64(DataKek.primaryKey(), payload);
        } catch (RuntimeException primaryFailed) {
            if (DataKek.dedicatedKeyConfigured()) {
                return AesGcm.decryptFromBase64(DataKek.legacyMarketplaceKey(), payload);
            }
            throw new IllegalStateException("Unable to decrypt marketplace credential", primaryFailed);
        }
    }

    private String decryptV2(String stored) {
        String rest = stored.substring(PREFIX_V2.length());
        int split = rest.indexOf(':');
        if (split <= 0 || sellerKeys == null) {
            throw new IllegalStateException("Unable to decrypt marketplace credential");
        }
        long userId = Long.parseLong(rest.substring(0, split));
        String payload = rest.substring(split + 1);
        try {
            return AesGcm.decryptFromBase64(sellerKeys.dekFor(userId), payload);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Unable to decrypt marketplace credential", ex);
        }
    }

    private static String encryptWithKey(byte[] key, String prefix, String plain) {
        if (!StringUtils.hasText(plain)) {
            return plain;
        }
        if (plain.startsWith(PREFIX_V1) || plain.startsWith(PREFIX_V2)) {
            return plain;
        }
        return prefix + AesGcm.encryptToBase64(key, plain);
    }
}
