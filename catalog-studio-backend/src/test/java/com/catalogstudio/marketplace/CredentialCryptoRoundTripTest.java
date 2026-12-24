package com.catalogstudio.marketplace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import org.junit.jupiter.api.Test;

class CredentialCryptoRoundTripTest {

    @Test
    void encryptDecryptAndLegacyPlaintextStillReadable() {
        CatalogStudioProperties properties = mock(CatalogStudioProperties.class);
        when(properties.jwt()).thenReturn(new CatalogStudioProperties.Jwt(
                "secret-secret-secret-secret-secret-12", 15, 7));
        CredentialCrypto crypto = new CredentialCrypto(properties);
        String encrypted = crypto.encrypt("meesho-secret");
        assertThat(encrypted).startsWith("enc:v1:");
        assertThat(crypto.decrypt(encrypted)).isEqualTo("meesho-secret");
        assertThat(crypto.decrypt("plain-legacy")).isEqualTo("plain-legacy");
        assertThat(crypto.encryptForSeller(9L, "seller-secret")).startsWith("enc:v1:");
        assertThat(crypto.decrypt(crypto.encryptForSeller(9L, "seller-secret"))).isEqualTo("seller-secret");
    }
}
