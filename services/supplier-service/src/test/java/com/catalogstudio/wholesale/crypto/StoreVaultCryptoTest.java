package com.catalogstudio.wholesale.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.catalogstudio.common.crypto.AesGcm;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class StoreVaultCryptoTest {

    @Test
    void ownerKeyWrapsDekAndWrongKeyCannotUnwrap() {
        String vaultKey = StoreVaultService.newVaultKey();
        byte[] salt = "0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        byte[] dek = AesGcm.randomKey();
        String wrapped = AesGcm.wrapKey(StoreVaultService.derive(vaultKey, salt, 20_000), dek);

        byte[] opened = AesGcm.unwrapKey(StoreVaultService.derive(vaultKey, salt, 20_000), wrapped);
        assertArrayEquals(dek, opened);

        assertThrows(RuntimeException.class, () ->
                AesGcm.unwrapKey(StoreVaultService.derive("CSVK-WRONG-KEY-VALUE-0001", salt, 20_000), wrapped));
    }

    @Test
    void platformKekCannotOpenOwnerWrappedDek() {
        String vaultKey = StoreVaultService.newVaultKey();
        byte[] salt = "fedcba9876543210".getBytes(StandardCharsets.US_ASCII);
        byte[] dek = AesGcm.randomKey();
        byte[] ownerKek = StoreVaultService.derive(vaultKey, salt, 20_000);
        String wrapped = AesGcm.wrapKey(ownerKek, dek);
        byte[] platformKek = AesGcm.randomKey();
        assertThrows(RuntimeException.class, () -> AesGcm.unwrapKey(platformKek, wrapped));
    }

    @Test
    void billPayloadRoundTripAndPdfEnvelope() {
        byte[] dek = AesGcm.randomKey();
        String sealed = BillAmountCrypto.encrypt(dek, 9L, "{\"grandTotal\":\"118.00\"}");
        assertTrue(sealed.startsWith("enc:v3:s9:"));
        assertEquals("{\"grandTotal\":\"118.00\"}", BillAmountCrypto.decrypt(dek, sealed));
        assertNotEquals("118.00", sealed);

        byte[] pdf = "%PDF-1.4 demo".getBytes(StandardCharsets.US_ASCII);
        byte[] packed = AesGcm.encrypt(dek, pdf);
        byte[] prefix = "vaultpdf:v1:".getBytes(StandardCharsets.US_ASCII);
        byte[] stored = new byte[prefix.length + packed.length];
        System.arraycopy(prefix, 0, stored, 0, prefix.length);
        System.arraycopy(packed, 0, stored, prefix.length, packed.length);
        assertTrue(StoreVaultService.vaultPdf(stored));
        assertFalse(StoreVaultService.vaultPdf(pdf));
        byte[] cipher = new byte[packed.length];
        System.arraycopy(stored, prefix.length, cipher, 0, packed.length);
        assertArrayEquals(pdf, AesGcm.decrypt(dek, cipher));
        assertEquals(32, Base64.getDecoder().decode(
                StoreVaultService.normalize(StoreVaultService.newVaultKey()).substring(4)).length);
    }

    @Test
    void recoveryCodeWrapsDekAndHashDoesNotRevealCode() {
        String recovery = StoreVaultService.newPrefixedKey("CSRC");
        byte[] salt = "recovery-salt-16".getBytes(StandardCharsets.US_ASCII);
        byte[] dek = AesGcm.randomKey();
        String wrapped = AesGcm.wrapKey(StoreVaultService.derive(recovery, salt, 20_000), dek);
        assertArrayEquals(dek, AesGcm.unwrapKey(StoreVaultService.derive(recovery, salt, 20_000), wrapped));
        assertNotEquals(recovery, StoreVaultService.hashCode(recovery));
        assertEquals(StoreVaultService.hashCode(recovery), StoreVaultService.hashCode(recovery.replace("-", "")));
        assertThrows(RuntimeException.class, () ->
                AesGcm.unwrapKey(StoreVaultService.derive("CSRC-WRONG-CODE-0001", salt, 20_000), wrapped));
    }

    @Test
    void khataPayloadRoundTrip() {
        byte[] dek = AesGcm.randomKey();
        String sealed = KhataAmountCrypto.encrypt(dek, 4L, "{\"currentBalance\":\"250.00\"}");
        assertTrue(sealed.startsWith("enc:v4:k4:"));
        assertEquals("{\"currentBalance\":\"250.00\"}", KhataAmountCrypto.decrypt(dek, sealed));
        assertNotEquals("250.00", sealed);
    }

    @Test
    void buyerCopyRoundTripDoesNotUseOwnerDek() {
        String sealed = BillAmountCrypto.encryptBuyer("{\"grandTotal\":\"118.00\"}");
        assertTrue(sealed.startsWith("buy:v1:"));
        assertEquals("{\"grandTotal\":\"118.00\"}", BillAmountCrypto.decryptBuyer(sealed));
        assertNotEquals("118.00", sealed);
        byte[] dek = AesGcm.randomKey();
        assertThrows(RuntimeException.class, () -> BillAmountCrypto.decrypt(dek, sealed));
    }
}
