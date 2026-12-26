package com.catalogstudio.events.supplier;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record WholesaleOrderLifecycleEvent(
        String type,
        UUID orderId,
        String orderNumber,
        Long storeOwnerUserId,
        Long buyerUserId,
        String buyerEmail,
        String buyerName,
        String storeName,
        String status,
        BigDecimal grandTotal,
        String billPdfUrl,
        Instant occurredAt,
        String detail,
        List<Long> storeRecipientUserIds
) {
    public static final String PLACED = "PLACED";
    public static final String PAYMENT_SUBMITTED = "PAYMENT_SUBMITTED";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String REJECTED = "REJECTED";
    public static final String DISPATCHED = "DISPATCHED";
    public static final String FULFILLED = "FULFILLED";
    public static final String BILL_READY = "BILL_READY";
    public static final String RETURN_REQUESTED = "RETURN_REQUESTED";
    public static final String EXCHANGE_REQUESTED = "EXCHANGE_REQUESTED";
    public static final String RETURN_RECEIVED = "RETURN_RECEIVED";
    public static final String REFUND_INITIATED = "REFUND_INITIATED";
    public static final String REFUNDED = "REFUNDED";
    public static final String EXCHANGE_DISPATCHED = "EXCHANGE_DISPATCHED";

    /** Backward-compatible 12-argument constructor for existing callers. */
    public WholesaleOrderLifecycleEvent(
            String type,
            UUID orderId,
            String orderNumber,
            Long storeOwnerUserId,
            Long buyerUserId,
            String buyerEmail,
            String buyerName,
            String storeName,
            String status,
            BigDecimal grandTotal,
            String billPdfUrl,
            Instant occurredAt
    ) {
        this(
                type,
                orderId,
                orderNumber,
                storeOwnerUserId,
                buyerUserId,
                buyerEmail,
                buyerName,
                storeName,
                status,
                grandTotal,
                billPdfUrl,
                occurredAt,
                null,
                null);
    }
}
