package com.catalogstudio.wholesale.entity;

import com.catalogstudio.wholesale.crypto.BillAmountCrypto;
import com.catalogstudio.wholesale.crypto.StoreFieldCrypto;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostUpdate;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.util.StringUtils;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "wholesale_orders")
public class WholesaleOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(name = "buyer_user_id", updatable = false)
    private Long buyerUserId;

    @Column(name = "store_id", nullable = false, updatable = false)
    private Long storeId;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Status status = Status.PLACED;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Source source = Source.ONLINE;

    @Column(name = "buyer_note", columnDefinition = "text")
    private String buyerNote;

    @Column(name = "supplier_note", columnDefinition = "text")
    private String supplierNote;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "accepted_total", precision = 14, scale = 2)
    private BigDecimal acceptedTotal;

    @Column(name = "buyer_name", length = 160)
    private String buyerName;

    @Column(name = "buyer_email")
    private String buyerEmail;

    @Column(name = "buyer_mobile", length = 20)
    private String buyerMobile;

    @Column(name = "buyer_gstin", length = 20)
    private String buyerGstin;

    @Column(name = "buyer_address", length = 500)
    private String buyerAddress;

    @Column(name = "buyer_mobile_updated_at")
    private Instant buyerMobileUpdatedAt;

    @Column(name = "bill_pdf_url", length = 500)
    private String billPdfUrl;

    @Column(name = "bill_pdf_storage_key", length = 255)
    private String billPdfStorageKey;

    @Column(name = "bill_emailed_at")
    private Instant billEmailedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Builder.Default
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "taxable_amount", precision = 14, scale = 2)
    private BigDecimal taxableAmount;

    @Builder.Default
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "cgst_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Builder.Default
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "sgst_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Builder.Default
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "igst_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "supply_type", nullable = false, length = 16)
    private String supplyType = "INTRA_STATE";

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "gst_percent", precision = 5, scale = 2)
    private BigDecimal gstPercent;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "grand_total", precision = 14, scale = 2)
    private BigDecimal grandTotal;

    @Column(name = "bill_amounts_enc", columnDefinition = "text")
    private String billAmountsEnc;

    @Column(name = "buyer_amounts_enc", columnDefinition = "text")
    private String buyerAmountsEnc;

    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainSubtotal;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainAcceptedTotal;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainDiscountAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainTaxableAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainCgstAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainSgstAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainIgstAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainGstPercent;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainGrandTotal;
    @Transient
    @Builder.Default
    private boolean amountsReadable = true;

    @Column(name = "coupon_code", length = 40)
    private String couponCode;

    @Builder.Default
    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "estimated_dispatch_at")
    private Instant estimatedDispatchAt;

    @Column(name = "payment_confirmation_note", columnDefinition = "text")
    private String paymentConfirmationNote;

    @Column(name = "payment_receipt_url", length = 500)
    private String paymentReceiptUrl;

    @Column(name = "payment_receipt_storage_key", length = 255)
    private String paymentReceiptStorageKey;

    @Column(name = "payment_submitted_at")
    private Instant paymentSubmittedAt;

    @Column(name = "courier_name", length = 120)
    private String courierName;

    @Column(name = "courier_tracking_number", length = 120)
    private String courierTrackingNumber;

    @Column(name = "courier_tracking_url", length = 500)
    private String courierTrackingUrl;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "return_type", length = 20)
    private String returnType;

    @Column(name = "return_reason", columnDefinition = "text")
    private String returnReason;

    @Column(name = "return_courier_name", length = 120)
    private String returnCourierName;

    @Column(name = "return_tracking_number", length = 120)
    private String returnTrackingNumber;

    @Column(name = "return_tracking_url", length = 500)
    private String returnTrackingUrl;

    @Column(name = "return_shipped_at")
    private Instant returnShippedAt;

    @Column(name = "return_received_at")
    private Instant returnReceivedAt;

    @Column(name = "product_check_result", length = 20)
    private String productCheckResult;

    @Column(name = "product_check_note", columnDefinition = "text")
    private String productCheckNote;

    @Column(name = "product_checked_at")
    private Instant productCheckedAt;

    @Column(name = "refund_initiated_at")
    private Instant refundInitiatedAt;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    @Column(name = "refund_note", columnDefinition = "text")
    private String refundNote;

    @Column(name = "buyer_refund_bank_account_name", length = 160)
    private String buyerRefundBankAccountName;

    @Column(name = "buyer_refund_bank_account_number", length = 512)
    private String buyerRefundBankAccountNumber;

    @Column(name = "buyer_refund_bank_name", length = 120)
    private String buyerRefundBankName;

    @Column(name = "buyer_refund_bank_ifsc", length = 20)
    private String buyerRefundBankIfsc;

    @Column(name = "buyer_refund_bank_branch", length = 120)
    private String buyerRefundBankBranch;

    @Column(name = "buyer_refund_bank_verified_at")
    private Instant buyerRefundBankVerifiedAt;

    @Column(name = "exchange_courier_name", length = 120)
    private String exchangeCourierName;

    @Column(name = "exchange_tracking_number", length = 120)
    private String exchangeTrackingNumber;

    @Column(name = "exchange_tracking_url", length = 500)
    private String exchangeTrackingUrl;

    @Column(name = "exchange_dispatched_at")
    private Instant exchangeDispatchedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        if (placedAt == null) {
            placedAt = now;
        }
        createdAt = now;
        updatedAt = now;
        buyerRefundBankAccountNumber = StoreFieldCrypto.protect(storeId, buyerRefundBankAccountNumber);
        BillAmountCrypto.beforeSave(this);
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
        buyerRefundBankAccountNumber = StoreFieldCrypto.protect(storeId, buyerRefundBankAccountNumber);
        BillAmountCrypto.beforeSave(this);
    }

    @PostLoad
    @PostPersist
    @PostUpdate
    void afterLoadOrSave() {
        BillAmountCrypto.afterLoad(this);
    }

    public String storedRefundBankAccountNumber() {
        return buyerRefundBankAccountNumber;
    }

    public String getBuyerRefundBankAccountNumber() {
        return StoreFieldCrypto.reveal(storeId, buyerRefundBankAccountNumber);
    }

    public void setBuyerRefundBankAccountNumber(String buyerRefundBankAccountNumber) {
        this.buyerRefundBankAccountNumber = buyerRefundBankAccountNumber;
    }

    public void sealRefundBankAccount() {
        buyerRefundBankAccountNumber = StoreFieldCrypto.protect(storeId, buyerRefundBankAccountNumber);
    }

    public String storedBillAmountsEnc() {
        return billAmountsEnc;
    }

    public void storeBillAmountsEnc(String billAmountsEnc) {
        this.billAmountsEnc = billAmountsEnc;
    }

    public String storedBuyerAmountsEnc() {
        return buyerAmountsEnc;
    }

    public void storeBuyerAmountsEnc(String buyerAmountsEnc) {
        this.buyerAmountsEnc = buyerAmountsEnc;
    }

    public boolean amountsReadable() {
        return amountsReadable;
    }

    public void markAmountsReadable(boolean amountsReadable) {
        this.amountsReadable = amountsReadable;
    }

    public BigDecimal getSubtotal() {
        return readAmount(plainSubtotal, subtotal);
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
        this.plainSubtotal = subtotal;
    }

    public BigDecimal getAcceptedTotal() {
        return readAmount(plainAcceptedTotal, acceptedTotal);
    }

    public void setAcceptedTotal(BigDecimal acceptedTotal) {
        this.acceptedTotal = acceptedTotal;
        this.plainAcceptedTotal = acceptedTotal;
    }

    public BigDecimal getDiscountAmount() {
        return readAmount(plainDiscountAmount, discountAmount);
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
        this.plainDiscountAmount = discountAmount;
    }

    public BigDecimal getTaxableAmount() {
        return readAmount(plainTaxableAmount, taxableAmount);
    }

    public void setTaxableAmount(BigDecimal taxableAmount) {
        this.taxableAmount = taxableAmount;
        this.plainTaxableAmount = taxableAmount;
    }

    public BigDecimal getCgstAmount() {
        return readAmount(plainCgstAmount, cgstAmount);
    }

    public void setCgstAmount(BigDecimal cgstAmount) {
        this.cgstAmount = cgstAmount;
        this.plainCgstAmount = cgstAmount;
    }

    public BigDecimal getSgstAmount() {
        return readAmount(plainSgstAmount, sgstAmount);
    }

    public void setSgstAmount(BigDecimal sgstAmount) {
        this.sgstAmount = sgstAmount;
        this.plainSgstAmount = sgstAmount;
    }

    public BigDecimal getIgstAmount() {
        return readAmount(plainIgstAmount, igstAmount);
    }

    public void setIgstAmount(BigDecimal igstAmount) {
        this.igstAmount = igstAmount;
        this.plainIgstAmount = igstAmount;
    }

    public BigDecimal getGstPercent() {
        return readAmount(plainGstPercent, gstPercent);
    }

    public void setGstPercent(BigDecimal gstPercent) {
        this.gstPercent = gstPercent;
        this.plainGstPercent = gstPercent;
    }

    public BigDecimal getGrandTotal() {
        return readAmount(plainGrandTotal, grandTotal);
    }

    public void setGrandTotal(BigDecimal grandTotal) {
        this.grandTotal = grandTotal;
        this.plainGrandTotal = grandTotal;
    }

    public BigDecimal plainSubtotal() {
        return sealedAndReadable() ? plainSubtotal : subtotal;
    }

    public BigDecimal plainAcceptedTotal() {
        return sealedAndReadable() ? plainAcceptedTotal : acceptedTotal;
    }

    public BigDecimal plainDiscountAmount() {
        return sealedAndReadable() ? plainDiscountAmount : discountAmount;
    }

    public BigDecimal plainTaxableAmount() {
        return sealedAndReadable() ? plainTaxableAmount : taxableAmount;
    }

    public BigDecimal plainCgstAmount() {
        return sealedAndReadable() ? plainCgstAmount : cgstAmount;
    }

    public BigDecimal plainSgstAmount() {
        return sealedAndReadable() ? plainSgstAmount : sgstAmount;
    }

    public BigDecimal plainIgstAmount() {
        return sealedAndReadable() ? plainIgstAmount : igstAmount;
    }

    public BigDecimal plainGstPercent() {
        return sealedAndReadable() ? plainGstPercent : gstPercent;
    }

    public BigDecimal plainGrandTotal() {
        return sealedAndReadable() ? plainGrandTotal : grandTotal;
    }

    public void restorePlainTotals(
            BigDecimal subtotal,
            BigDecimal acceptedTotal,
            BigDecimal discountAmount,
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal gstPercent,
            BigDecimal grandTotal) {
        this.plainSubtotal = subtotal;
        this.plainAcceptedTotal = acceptedTotal;
        this.plainDiscountAmount = discountAmount;
        this.plainTaxableAmount = taxableAmount;
        this.plainCgstAmount = cgstAmount;
        this.plainSgstAmount = sgstAmount;
        this.plainIgstAmount = igstAmount;
        this.plainGstPercent = gstPercent;
        this.plainGrandTotal = grandTotal;
        this.amountsReadable = true;
    }

    public void clearNumericTotals() {
        this.subtotal = BigDecimal.ZERO;
        this.acceptedTotal = null;
        this.discountAmount = BigDecimal.ZERO;
        this.taxableAmount = null;
        this.cgstAmount = BigDecimal.ZERO;
        this.sgstAmount = BigDecimal.ZERO;
        this.igstAmount = BigDecimal.ZERO;
        this.gstPercent = null;
        this.grandTotal = null;
    }

    public void rewrapBillAmounts(byte[] oldDek, byte[] newDek) {
        if (!StringUtils.hasText(billAmountsEnc)) {
            return;
        }
        String json = BillAmountCrypto.decrypt(oldDek, billAmountsEnc);
        billAmountsEnc = BillAmountCrypto.encrypt(newDek, storeId, json);
        clearNumericTotals();
    }

    private boolean sealedAndReadable() {
        return StringUtils.hasText(billAmountsEnc) && amountsReadable;
    }

    private BigDecimal readAmount(BigDecimal plain, BigDecimal stored) {
        if (StringUtils.hasText(billAmountsEnc) && !amountsReadable) {
            throw StoreVaultService.locked();
        }
        return sealedAndReadable() ? plain : stored;
    }

    public enum Status {
        PLACED,
        ACCEPTED,
        REJECTED,
        CANCELLED,
        PAYMENT_SUBMITTED,
        READY_FOR_DISPATCH,
        DISPATCHED,
        RETURN_REQUESTED,
        RETURN_IN_TRANSIT,
        RETURN_RECEIVED,
        PRODUCT_CHECKING,
        REFUND_INITIATED,
        REFUNDED,
        EXCHANGE_REQUESTED,
        EXCHANGE_IN_TRANSIT,
        EXCHANGE_RECEIVED,
        EXCHANGE_CHECKING,
        EXCHANGE_ACCEPTED,
        EXCHANGE_READY_TO_SHIP,
        EXCHANGE_DISPATCHED,
        FULFILLED
    }

    public enum Source {
        ONLINE, MANUAL
    }
}