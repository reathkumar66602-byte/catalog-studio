package com.catalogstudio.marketplace.oms;

import com.catalogstudio.marketplace.meesho.MeeshoRemoteOrder;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Resolve unit selling price from channel payload for analytics / OMS. */
public final class ChannelOrderPricing {

    private ChannelOrderPricing() {}

    public static BigDecimal unitPrice(MeeshoRemoteOrder item) {
        if (item == null) {
            return null;
        }
        if (item.price() != null && item.price() > 0) {
            return BigDecimal.valueOf(item.price()).setScale(2, RoundingMode.HALF_UP);
        }
        return fromRaw(item.raw());
    }

    public static BigDecimal fromRaw(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        for (String key : new String[] {
            "price", "orderPrice", "supplierPrice", "sellingPrice", "finalPrice", "Amount", "amount"
        }) {
            Object value = raw.get(key);
            BigDecimal parsed = toMoney(value);
            if (parsed != null) {
                return parsed;
            }
        }
        Object orderTotal = raw.get("OrderTotal");
        if (orderTotal instanceof Map<?, ?> map) {
            BigDecimal parsed = toMoney(map.get("Amount"));
            if (parsed != null) {
                return parsed;
            }
        }
        return null;
    }

    private static BigDecimal toMoney(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            double n = number.doubleValue();
            return n > 0 ? BigDecimal.valueOf(n).setScale(2, RoundingMode.HALF_UP) : null;
        }
        try {
            double n = Double.parseDouble(String.valueOf(value).replace(",", "").trim());
            return n > 0 ? BigDecimal.valueOf(n).setScale(2, RoundingMode.HALF_UP) : null;
        } catch (Exception ex) {
            return null;
        }
    }
}
