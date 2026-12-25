package com.catalogstudio.wholesale.entity;

import com.catalogstudio.wholesale.crypto.BillAmountCrypto;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "wholesale_order_items")
public class WholesaleOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "order_id", nullable = false, updatable = false)
    private Long orderId;

    @Column(name = "store_id")
    private Long storeId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private Long variantId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Column(name = "product_title", nullable = false)
    private String productTitle;

    @Column(name = "color_label", length = 80)
    private String colorLabel;

    @Column(name = "size_label", length = 40)
    private String sizeLabel;

    @Column(length = 120)
    private String sku;

    @Column(name = "hsn_sac", length = 16)
    private String hsnSac;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "accepted_unit_price", precision = 12, scale = 2)
    private BigDecimal acceptedUnitPrice;

    @Column(nullable = false)
    private int quantity;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "line_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "item_amounts_enc", columnDefinition = "text")
    private String itemAmountsEnc;

    @Column(name = "buyer_item_amounts_enc", columnDefinition = "text")
    private String buyerItemAmountsEnc;

    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainUnitPrice;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainAcceptedUnitPrice;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainLineTotal;
    @Transient
    @Builder.Default
    private boolean amountsReadable = true;

    @PrePersist
    void prePersist() {
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        BillAmountCrypto.beforeSave(this);
    }

    @PreUpdate
    void preUpdate() {
        BillAmountCrypto.beforeSave(this);
    }

    @PostLoad
    @PostPersist
    @PostUpdate
    void afterLoadOrSave() {
        BillAmountCrypto.afterLoad(this);
    }

    public String storedItemAmountsEnc() {
        return itemAmountsEnc;
    }

    public void storeItemAmountsEnc(String itemAmountsEnc) {
        this.itemAmountsEnc = itemAmountsEnc;
    }

    public String storedBuyerItemAmountsEnc() {
        return buyerItemAmountsEnc;
    }

    public void storeBuyerItemAmountsEnc(String buyerItemAmountsEnc) {
        this.buyerItemAmountsEnc = buyerItemAmountsEnc;
    }

    public boolean amountsReadable() {
        return amountsReadable;
    }

    public void markAmountsReadable(boolean amountsReadable) {
        this.amountsReadable = amountsReadable;
    }

    public BigDecimal getUnitPrice() {
        return readAmount(plainUnitPrice, unitPrice);
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
        this.plainUnitPrice = unitPrice;
    }

    public BigDecimal getAcceptedUnitPrice() {
        return readAmount(plainAcceptedUnitPrice, acceptedUnitPrice);
    }

    public void setAcceptedUnitPrice(BigDecimal acceptedUnitPrice) {
        this.acceptedUnitPrice = acceptedUnitPrice;
        this.plainAcceptedUnitPrice = acceptedUnitPrice;
    }

    public BigDecimal getLineTotal() {
        return readAmount(plainLineTotal, lineTotal);
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
        this.plainLineTotal = lineTotal;
    }

    public BigDecimal plainUnitPrice() {
        return sealedAndReadable() ? plainUnitPrice : unitPrice;
    }

    public BigDecimal plainAcceptedUnitPrice() {
        return sealedAndReadable() ? plainAcceptedUnitPrice : acceptedUnitPrice;
    }

    public BigDecimal plainLineTotal() {
        return sealedAndReadable() ? plainLineTotal : lineTotal;
    }

    public void restorePlainPrices(BigDecimal unitPrice, BigDecimal acceptedUnitPrice, BigDecimal lineTotal) {
        this.plainUnitPrice = unitPrice;
        this.plainAcceptedUnitPrice = acceptedUnitPrice;
        this.plainLineTotal = lineTotal;
        this.amountsReadable = true;
    }

    public void clearNumericPrices() {
        this.unitPrice = BigDecimal.ZERO;
        this.acceptedUnitPrice = null;
        this.lineTotal = BigDecimal.ZERO;
    }

    public void rewrapItemAmounts(byte[] oldDek, byte[] newDek) {
        if (!StringUtils.hasText(itemAmountsEnc)) {
            return;
        }
        String json = BillAmountCrypto.decrypt(oldDek, itemAmountsEnc);
        itemAmountsEnc = BillAmountCrypto.encrypt(newDek, storeId, json);
        clearNumericPrices();
    }

    private boolean sealedAndReadable() {
        return StringUtils.hasText(itemAmountsEnc) && amountsReadable;
    }

    private BigDecimal readAmount(BigDecimal plain, BigDecimal stored) {
        if (StringUtils.hasText(itemAmountsEnc) && !amountsReadable) {
            throw StoreVaultService.locked();
        }
        return sealedAndReadable() ? plain : stored;
    }
}
