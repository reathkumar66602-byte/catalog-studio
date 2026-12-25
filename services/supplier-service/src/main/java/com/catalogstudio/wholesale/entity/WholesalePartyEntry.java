package com.catalogstudio.wholesale.entity;

import com.catalogstudio.wholesale.crypto.KhataAmountCrypto;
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
@Table(name = "wholesale_party_entries")
public class WholesalePartyEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "store_id", nullable = false, updatable = false)
    private Long storeId;

    @Column(name = "party_id", nullable = false, updatable = false)
    private Long partyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 24)
    private EntryType entryType;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(name = "balance_after", precision = 14, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "entry_amounts_enc", columnDefinition = "text")
    private String entryAmountsEnc;

    @Column(name = "payment_mode", length = 24)
    private String paymentMode;

    @Column(name = "reference_id", length = 80)
    private String referenceId;

    @Column(length = 500)
    private String note;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainAmount;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainBalanceAfter;
    @Transient
    @Builder.Default
    private boolean amountsReadable = true;

    @PrePersist
    void prePersist() {
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        KhataAmountCrypto.beforeSave(this);
    }

    @PreUpdate
    void preUpdate() {
        KhataAmountCrypto.beforeSave(this);
    }

    @PostLoad
    @PostPersist
    @PostUpdate
    void afterLoadOrSave() {
        KhataAmountCrypto.afterLoad(this);
    }

    public String storedEntryAmountsEnc() {
        return entryAmountsEnc;
    }

    public void storeEntryAmountsEnc(String entryAmountsEnc) {
        this.entryAmountsEnc = entryAmountsEnc;
    }

    public boolean amountsReadable() {
        return amountsReadable;
    }

    public void markAmountsReadable(boolean amountsReadable) {
        this.amountsReadable = amountsReadable;
    }

    public BigDecimal getAmount() {
        return readAmount(plainAmount, amount);
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
        this.plainAmount = amount;
    }

    public BigDecimal getBalanceAfter() {
        return readAmount(plainBalanceAfter, balanceAfter);
    }

    public void setBalanceAfter(BigDecimal balanceAfter) {
        this.balanceAfter = balanceAfter;
        this.plainBalanceAfter = balanceAfter;
    }

    public BigDecimal plainAmount() {
        return sealedAndReadable() ? plainAmount : amount;
    }

    public BigDecimal plainBalanceAfter() {
        return sealedAndReadable() ? plainBalanceAfter : balanceAfter;
    }

    public void restorePlainAmounts(BigDecimal amount, BigDecimal balanceAfter) {
        this.plainAmount = amount;
        this.plainBalanceAfter = balanceAfter;
        this.amountsReadable = true;
    }

    public void clearNumericAmounts() {
        this.amount = null;
        this.balanceAfter = null;
    }

    public void rewrapEntryAmounts(byte[] oldDek, byte[] newDek) {
        if (!StringUtils.hasText(entryAmountsEnc)) {
            return;
        }
        String json = KhataAmountCrypto.decrypt(oldDek, entryAmountsEnc);
        entryAmountsEnc = KhataAmountCrypto.encrypt(newDek, storeId, json);
        clearNumericAmounts();
    }

    private boolean sealedAndReadable() {
        return StringUtils.hasText(entryAmountsEnc) && amountsReadable;
    }

    private BigDecimal readAmount(BigDecimal plain, BigDecimal stored) {
        if (StringUtils.hasText(entryAmountsEnc) && !amountsReadable) {
            throw StoreVaultService.locked();
        }
        return sealedAndReadable() ? plain : stored;
    }

    public enum EntryType {
        OPENING,
        DEBIT_BILL,
        CREDIT_PAYMENT,
        CREDIT_NOTE
    }
}
