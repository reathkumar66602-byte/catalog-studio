package com.catalogstudio.wholesale;

import static org.assertj.core.api.Assertions.assertThat;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import org.junit.jupiter.api.Test;

class StoreFieldCryptoTest {

    @Test
    void aesRoundTripAndLegacyPlaintextMarker() {
        byte[] key = DataKek.primaryKey();
        String encoded = AesGcm.encryptToBase64(key, "123456789012");
        assertThat(AesGcm.decryptFromBase64(key, encoded)).isEqualTo("123456789012");
        assertThat(encoded).doesNotContain("123456789012");
    }
}
