package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.wholesale.entity.WholesaleParty;
import com.catalogstudio.wholesale.entity.WholesalePartyEntry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Seals Party Khata balances with the same owner-held vault DEK used for bills.
 * Dual-read: rows without ciphertext stay plaintext until the owner confirms.
 */
@Component
@RequiredArgsConstructor
public class KhataAmountCrypto {

    public static final String PREFIX = "enc:v4:k";

    private static volatile KhataAmountCrypto INSTANCE;

    private final StoreVaultService vault;
    private final ObjectMapper mapper;

    @PostConstruct
    void register() {
        INSTANCE = this;
    }

    public static void afterLoad(WholesaleParty party) {
        if (INSTANCE != null) {
            INSTANCE.revealParty(party);
        } else {
            party.markAmountsReadable(true);
        }
    }

    public static void afterLoad(WholesalePartyEntry entry) {
        if (INSTANCE != null) {
            INSTANCE.revealEntry(entry);
        } else {
            entry.markAmountsReadable(true);
        }
    }

    public static void beforeSave(WholesaleParty party) {
        if (INSTANCE != null) {
            INSTANCE.sealParty(party);
        }
    }

    public static void beforeSave(WholesalePartyEntry entry) {
        if (INSTANCE != null) {
            INSTANCE.sealEntry(entry);
        }
    }

    private void revealParty(WholesaleParty party) {
        if (vault.rewrapping()) {
            party.markAmountsReadable(true);
            return;
        }
        if (!StringUtils.hasText(party.storedPartyAmountsEnc())) {
            party.markAmountsReadable(true);
            return;
        }
        byte[] dek = vault.dekIfUnlocked(party.getStoreId());
        if (dek == null) {
            party.markAmountsReadable(false);
            return;
        }
        applyParty(party, decrypt(dek, party.storedPartyAmountsEnc()));
        party.markAmountsReadable(true);
    }

    private void revealEntry(WholesalePartyEntry entry) {
        if (vault.rewrapping()) {
            entry.markAmountsReadable(true);
            return;
        }
        if (!StringUtils.hasText(entry.storedEntryAmountsEnc())) {
            entry.markAmountsReadable(true);
            return;
        }
        byte[] dek = vault.dekIfUnlocked(entry.getStoreId());
        if (dek == null) {
            entry.markAmountsReadable(false);
            return;
        }
        applyEntry(entry, decrypt(dek, entry.storedEntryAmountsEnc()));
        entry.markAmountsReadable(true);
    }

    private void sealParty(WholesaleParty party) {
        if (vault.rewrapping() || !vault.sealingEnabled(party.getStoreId())) {
            return;
        }
        if (StringUtils.hasText(party.storedPartyAmountsEnc()) && !party.amountsReadable()) {
            return;
        }
        byte[] dek = vault.dekIfUnlocked(party.getStoreId());
        if (dek == null) {
            return;
        }
        party.storePartyAmountsEnc(encrypt(dek, party.getStoreId(), partyPayload(party)));
        party.clearNumericBalances();
        party.markAmountsReadable(true);
    }

    private void sealEntry(WholesalePartyEntry entry) {
        if (vault.rewrapping() || !vault.sealingEnabled(entry.getStoreId())) {
            return;
        }
        if (StringUtils.hasText(entry.storedEntryAmountsEnc()) && !entry.amountsReadable()) {
            return;
        }
        byte[] dek = vault.dekIfUnlocked(entry.getStoreId());
        if (dek == null) {
            return;
        }
        entry.storeEntryAmountsEnc(encrypt(dek, entry.getStoreId(), entryPayload(entry)));
        entry.clearNumericAmounts();
        entry.markAmountsReadable(true);
    }

    private String partyPayload(WholesaleParty party) {
        ObjectNode node = mapper.createObjectNode();
        put(node, "openingBalance", party.plainOpeningBalance());
        put(node, "currentBalance", party.plainCurrentBalance());
        return node.toString();
    }

    private String entryPayload(WholesalePartyEntry entry) {
        ObjectNode node = mapper.createObjectNode();
        put(node, "amount", entry.plainAmount());
        put(node, "balanceAfter", entry.plainBalanceAfter());
        return node.toString();
    }

    private void applyParty(WholesaleParty party, String json) {
        JsonNode node = read(json);
        party.restorePlainBalances(decimal(node, "openingBalance"), decimal(node, "currentBalance"));
    }

    private void applyEntry(WholesalePartyEntry entry, String json) {
        JsonNode node = read(json);
        entry.restorePlainAmounts(decimal(node, "amount"), decimal(node, "balanceAfter"));
    }

    private JsonNode read(String json) {
        try {
            return mapper.readTree(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to read sealed khata amounts", ex);
        }
    }

    private static void put(ObjectNode node, String field, BigDecimal value) {
        if (value == null) {
            node.putNull(field);
        } else {
            node.put(field, value.toPlainString());
        }
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !StringUtils.hasText(value.asText())) {
            return null;
        }
        return new BigDecimal(value.asText());
    }

    public static String encrypt(byte[] dek, Long storeId, String plain) {
        return PREFIX + storeId + ":" + com.catalogstudio.common.crypto.AesGcm.encryptToBase64(dek, plain);
    }

    public static String decrypt(byte[] dek, String stored) {
        String rest = stored.substring(PREFIX.length());
        int split = rest.indexOf(':');
        String payload = split > 0 ? rest.substring(split + 1) : rest;
        return com.catalogstudio.common.crypto.AesGcm.decryptFromBase64(dek, payload);
    }
}
