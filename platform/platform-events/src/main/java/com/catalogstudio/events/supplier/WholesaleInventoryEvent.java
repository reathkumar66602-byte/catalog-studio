package com.catalogstudio.events.supplier;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Domain event emitted when a wholesale product is added, published to Live Stock, or hits low stock. */
public record WholesaleInventoryEvent(
        String type,
        UUID productId,
        String productTitle,
        String productCode,
        String storeName,
        Long storeOwnerUserId,
        Long actorUserId,
        List<Long> storeRecipientUserIds,
        BigDecimal minPrice,
        Integer totalStock,
        String variantLabel,
        Instant occurredAt
) {
    public static final String PRODUCT_ADDED = "PRODUCT_ADDED";
    public static final String PRODUCT_PUBLISHED = "PRODUCT_PUBLISHED";
    public static final String LOW_STOCK = "LOW_STOCK";
}
