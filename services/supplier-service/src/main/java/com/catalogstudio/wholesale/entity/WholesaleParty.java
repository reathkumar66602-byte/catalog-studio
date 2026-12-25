package com.catalogstudio.wholesale.entity;

import com.catalogstudio.wholesale.crypto.KhataAmountCrypto;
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
@Table(name = "wholesale_parties")
public class WholesaleParty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "store_id", nullable = false, updatable = false)
    private Long storeId;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(length = 20)
    private String phone;

    private String email;

    @Column(length = 20)
    private String gstin;

    @Column(length = 500)
    private String address;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Builder.Default
    @Column(name = "opening_balance", precision = 14, scale = 2)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Builder.Default
    @Column(name = "current_balance", precision = 14, scale = 2)
    private BigDecimal currentBalance = BigDecimal.ZERO;

    @Column(name = "party_amounts_enc", columnDefinition = "text")
    private String partyAmountsEnc;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainOpeningBalance;
    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private BigDecimal plainCurrentBalance;
    @Transient
    @Builder.Default
    private boolean amountsReadable = true;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        createdAt = now;
        updatedAt = now;
        KhataAmountCrypto.beforeSave(this);
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
        KhataAmountCrypto.beforeSave(this);
    }

    @PostLoad
    @PostPersist
    @PostUpdate
    void afterLoadOrSave() {
        KhataAmountCrypto.afterLoad(this);
    }

    public String storedPartyAmountsEnc() {
        return partyAmountsEnc;
    }

    public void storePartyAmountsEnc(String partyAmountsEnc) {
        this.partyAmountsEnc = partyAmountsEnc;
    }

    public boolean amountsReadable() {
        return amountsReadable;
    }

    public void markAmountsReadable(boolean amountsReadable) {
        this.amountsReadable = amountsReadable;
    }

    public BigDecimal getOpeningBalance() {
        return readAmount(plainOpeningBalance, openingBalance);
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = openingBalance;
        this.plainOpeningBalance = openingBalance;
    }

    public BigDecimal getCurrentBalance() {
        return readAmount(plainCurrentBalance, currentBalance);
    }

    public void setCurrentBalance(BigDecimal currentBalance) {
        this.currentBalance = currentBalance;
        this.plainCurrentBalance = currentBalance;
    }

    public BigDecimal plainOpeningBalance() {
        return sealedAndReadable() ? plainOpeningBalance : openingBalance;
    }

    public BigDecimal plainCurrentBalance() {
        return sealedAndReadable() ? plainCurrentBalance : currentBalance;
    }

    public void restorePlainBalances(BigDecimal openingBalance, BigDecimal currentBalance) {
        this.plainOpeningBalance = openingBalance;
        this.plainCurrentBalance = currentBalance;
        this.amountsReadable = true;
    }

    public void clearNumericBalances() {
        this.openingBalance = null;
        this.currentBalance = null;
    }

    public void rewrapPartyAmounts(byte[] oldDek, byte[] newDek) {
        if (!StringUtils.hasText(partyAmountsEnc)) {
            return;
        }
        String json = KhataAmountCrypto.decrypt(oldDek, partyAmountsEnc);
        partyAmountsEnc = KhataAmountCrypto.encrypt(newDek, storeId, json);
        clearNumericBalances();
    }

    private boolean sealedAndReadable() {
        return StringUtils.hasText(partyAmountsEnc) && amountsReadable;
    }

    private BigDecimal readAmount(BigDecimal plain, BigDecimal stored) {
        if (StringUtils.hasText(partyAmountsEnc) && !amountsReadable) {
            throw StoreVaultService.locked();
        }
        return sealedAndReadable() ? plain : stored;
    }
}
