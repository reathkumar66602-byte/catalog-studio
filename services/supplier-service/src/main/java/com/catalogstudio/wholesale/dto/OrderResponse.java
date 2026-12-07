package com.catalogstudio.wholesale.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String orderNumber,
        String status,
        String source,
        String buyerNote,
        String supplierNote,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxableAmount,
        BigDecimal cgstAmount,
        BigDecimal sgstAmount,
        BigDecimal gstPercent,
        BigDecimal grandTotal,
        String couponCode,
        String buyerName,
        String buyerEmail,
        String buyerMobile,
        String buyerGstin,
        String buyerAddress,
        BigDecimal acceptedTotal,
        String currency,
        Instant placedAt,
        Instant acceptedAt,
        Instant rejectedAt,
        Instant estimatedDispatchAt,
        String paymentConfirmationNote,
        String paymentReceiptUrl,
        Instant paymentSubmittedAt,
        OrderLogisticsDto outboundShipment,
        String returnType,
        String returnReason,
        OrderLogisticsDto returnShipment,
        String productCheckResult,
        String productCheckNote,
        Instant productCheckedAt,
        Instant refundInitiatedAt,
        Instant refundedAt,
        String refundNote,
        BankDetailsDto refundBank,
        OrderLogisticsDto exchangeShipment,
        String billPdfUrl,
        UUID storeId,
        String storeName,
        List<Item> items,
        /** Present after accept for buyer view. */
        SupplierContact supplierContact,
        /** Supplier bank for offline payment (buyer view after accept). */
        BankDetailsDto supplierBank,
        /** Present for the supplier (store owner) view. */
        BuyerInfo buyer,
        List<OrderTimelineItem> timeline
) {
    public record Item(
            UUID id,
            UUID variantId,
            UUID productId,
            String productTitle,
            String colorLabel,
            String sizeLabel,
            String sku,
            String hsnSac,
            BigDecimal unitPrice,
            BigDecimal acceptedUnitPrice,
            int quantity,
            BigDecimal lineTotal
    ) {}

    public record SupplierContact(String phone, String email) {}

    public record BuyerInfo(String name, String email, String mobile, String gstin, String address) {}
}
