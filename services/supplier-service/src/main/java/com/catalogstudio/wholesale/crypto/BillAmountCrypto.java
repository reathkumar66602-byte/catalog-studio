package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.common.crypto.AesGcm;
import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleOrderItem;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Seals bill totals and line prices with the owner-held vault DEK.
 * Dual-read: rows without ciphertext stay plaintext so checkout keeps working
 * until the owner confirms the vault.
 */
@Component
@RequiredArgsConstructor
public class BillAmountCrypto {

    public static final String PREFIX = "enc:v3:s";
    public static final String BUYER_PREFIX = "buy:v1:";

    private static volatile BillAmountCrypto INSTANCE;

    private final StoreVaultService vault;
    private final ObjectMapper mapper;

    @PostConstruct
    void register() {
        INSTANCE = this;
    }

    public static void afterLoad(WholesaleOrder order) {
        if (INSTANCE != null) {
            INSTANCE.revealOrder(order);
        } else {
            order.markAmountsReadable(true);
        }
    }

    public static void afterLoad(WholesaleOrderItem item) {
        if (INSTANCE != null) {
            INSTANCE.revealItem(item);
        } else {
            item.markAmountsReadable(true);
        }
    }

    public static void beforeSave(WholesaleOrder order) {
        if (INSTANCE != null) {
            INSTANCE.sealOrder(order);
        }
    }

    public static void beforeSave(WholesaleOrderItem item) {
        if (INSTANCE != null) {
            INSTANCE.sealItem(item);
        }
    }

    public static void afterSave(WholesaleOrder order) {
        if (INSTANCE != null) {
            INSTANCE.revealOrder(order);
        }
    }

    public static void afterSave(WholesaleOrderItem item) {
        if (INSTANCE != null) {
            INSTANCE.revealItem(item);
        }
    }

    public static String pdfUrl(WholesaleOrder order, boolean buyerView) {
        if (INSTANCE == null) {
            return order.getBillPdfUrl();
        }
        return INSTANCE.vault.pdfUrlFor(order, buyerView);
    }

    public static void openForBuyer(WholesaleOrder order) {
        if (INSTANCE != null) {
            INSTANCE.revealBuyerOrder(order);
        }
    }

    public static void openForBuyer(WholesaleOrderItem item) {
        if (INSTANCE != null) {
            INSTANCE.revealBuyerItem(item);
        }
    }

    private void revealOrder(WholesaleOrder order) {
        if (vault.rewrapping()) {
            order.markAmountsReadable(true);
            return;
        }
        if (!StringUtils.hasText(order.storedBillAmountsEnc())) {
            order.markAmountsReadable(true);
            return;
        }
        byte[] dek = vault.dekIfUnlocked(order.getStoreId());
        if (dek == null) {
            order.markAmountsReadable(false);
            return;
        }
        applyOrder(order, decrypt(dek, order.storedBillAmountsEnc()));
        order.markAmountsReadable(true);
    }

    private void revealItem(WholesaleOrderItem item) {
        if (vault.rewrapping()) {
            item.markAmountsReadable(true);
            return;
        }
        if (!StringUtils.hasText(item.storedItemAmountsEnc())) {
            item.markAmountsReadable(true);
            return;
        }
        Long storeId = item.getStoreId();
        byte[] dek = vault.dekIfUnlocked(storeId);
        if (dek == null) {
            item.markAmountsReadable(false);
            return;
        }
        applyItem(item, decrypt(dek, item.storedItemAmountsEnc()));
        item.markAmountsReadable(true);
    }

    private void sealOrder(WholesaleOrder order) {
        if (vault.rewrapping() || !vault.sealingEnabled(order.getStoreId())) {
            return;
        }
        if (StringUtils.hasText(order.storedBillAmountsEnc()) && !order.amountsReadable()) {
            return;
        }
        byte[] dek = vault.dekIfUnlocked(order.getStoreId());
        if (dek == null) {
            // Locked checkout: persist plaintext briefly, seal on next unlock.
            return;
        }
        if (!order.amountsReadable() && StringUtils.hasText(order.storedBillAmountsEnc())) {
            return;
        }
        String payload = orderPayload(order);
        order.storeBillAmountsEnc(encrypt(dek, order.getStoreId(), payload));
        order.storeBuyerAmountsEnc(encryptBuyer(payload));
        order.clearNumericTotals();
        order.markAmountsReadable(true);
    }

    private void sealItem(WholesaleOrderItem item) {
        Long storeId = item.getStoreId();
        if (vault.rewrapping() || storeId == null || !vault.sealingEnabled(storeId)) {
            return;
        }
        if (StringUtils.hasText(item.storedItemAmountsEnc()) && !item.amountsReadable()) {
            return;
        }
        byte[] dek = vault.dekIfUnlocked(storeId);
        if (dek == null) {
            return;
        }
        String payload = itemPayload(item);
        item.storeItemAmountsEnc(encrypt(dek, storeId, payload));
        item.storeBuyerItemAmountsEnc(encryptBuyer(payload));
        item.clearNumericPrices();
        item.markAmountsReadable(true);
    }

    private void revealBuyerOrder(WholesaleOrder order) {
        if (order.amountsReadable()) {
            return;
        }
        if (!StringUtils.hasText(order.storedBuyerAmountsEnc())) {
            return;
        }
        applyOrder(order, decryptBuyer(order.storedBuyerAmountsEnc()));
        order.markAmountsReadable(true);
    }

    private void revealBuyerItem(WholesaleOrderItem item) {
        if (item.amountsReadable()) {
            return;
        }
        if (!StringUtils.hasText(item.storedBuyerItemAmountsEnc())) {
            return;
        }
        applyItem(item, decryptBuyer(item.storedBuyerItemAmountsEnc()));
        item.markAmountsReadable(true);
    }

    private String orderPayload(WholesaleOrder order) {
        ObjectNode node = mapper.createObjectNode();
        put(node, "subtotal", order.plainSubtotal());
        put(node, "acceptedTotal", order.plainAcceptedTotal());
        put(node, "discountAmount", order.plainDiscountAmount());
        put(node, "taxableAmount", order.plainTaxableAmount());
        put(node, "cgstAmount", order.plainCgstAmount());
        put(node, "sgstAmount", order.plainSgstAmount());
        put(node, "igstAmount", order.plainIgstAmount());
        put(node, "gstPercent", order.plainGstPercent());
        put(node, "grandTotal", order.plainGrandTotal());
        return node.toString();
    }

    private String itemPayload(WholesaleOrderItem item) {
        ObjectNode node = mapper.createObjectNode();
        put(node, "unitPrice", item.plainUnitPrice());
        put(node, "acceptedUnitPrice", item.plainAcceptedUnitPrice());
        put(node, "lineTotal", item.plainLineTotal());
        return node.toString();
    }

    private void applyOrder(WholesaleOrder order, String json) {
        JsonNode node = read(json);
        order.restorePlainTotals(
                decimal(node, "subtotal"),
                decimal(node, "acceptedTotal"),
                decimal(node, "discountAmount"),
                decimal(node, "taxableAmount"),
                decimal(node, "cgstAmount"),
                decimal(node, "sgstAmount"),
                decimal(node, "igstAmount"),
                decimal(node, "gstPercent"),
                decimal(node, "grandTotal"));
    }

    private void applyItem(WholesaleOrderItem item, String json) {
        JsonNode node = read(json);
        item.restorePlainPrices(
                decimal(node, "unitPrice"),
                decimal(node, "acceptedUnitPrice"),
                decimal(node, "lineTotal"));
    }

    private JsonNode read(String json) {
        try {
            return mapper.readTree(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to read sealed bill amounts", ex);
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
        return PREFIX + storeId + ":" + AesGcm.encryptToBase64(dek, plain);
    }

    public static String encryptBuyer(String plain) {
        return BUYER_PREFIX + AesGcm.encryptToBase64(DataKek.primaryKey(), plain);
    }

    public static String decryptBuyer(String stored) {
        String payload = stored.startsWith(BUYER_PREFIX) ? stored.substring(BUYER_PREFIX.length()) : stored;
        return AesGcm.decryptFromBase64(DataKek.primaryKey(), payload);
    }

    public static String decrypt(byte[] dek, String stored) {
        String rest = stored.substring(PREFIX.length());
        int split = rest.indexOf(':');
        String payload = split > 0 ? rest.substring(split + 1) : rest;
        return AesGcm.decryptFromBase64(dek, payload);
    }
}
