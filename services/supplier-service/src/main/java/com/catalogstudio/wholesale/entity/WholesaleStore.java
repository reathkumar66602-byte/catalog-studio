package com.catalogstudio.wholesale.entity;

import com.catalogstudio.wholesale.crypto.StoreFieldCrypto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "wholesale_stores")
public class WholesaleStore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "owner_user_id", nullable = false, unique = true, updatable = false)
    private Long ownerUserId;

    @Column(name = "store_name", nullable = false, length = 160)
    private String storeName;

    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(nullable = false, length = 15)
    private String gstin;

    @Column(name = "gst_legal_name")
    private String gstLegalName;

    @Column(name = "gst_verified_at")
    private Instant gstVerifiedAt;

    @Builder.Default
    @Column(name = "gst_verification_status", nullable = false, length = 32)
    private String gstVerificationStatus = "PENDING";

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 120)
    private String city;

    @Column(length = 120)
    private String state;

    @Column(name = "address_line", length = 500)
    private String addressLine;

    @Column(length = 12)
    private String pincode;

    @Column(length = 512)
    private String pan;

    @Column(length = 20)
    private String phone;

    private String email;

    @Column(name = "bank_account_name", length = 160)
    private String bankAccountName;

    @Column(name = "bank_account_number", length = 512)
    private String bankAccountNumber;

    @Column(name = "bank_name", length = 120)
    private String bankName;

    @Column(name = "bank_ifsc", length = 20)
    private String bankIfsc;

    @Column(name = "bank_branch", length = 120)
    private String bankBranch;

    @Column(name = "invoice_terms", columnDefinition = "text")
    private String invoiceTerms;

    @Column(name = "return_policy_title", length = 160)
    private String returnPolicyTitle;

    @Column(name = "return_policy_description", columnDefinition = "text")
    private String returnPolicyDescription;

    @Column(name = "exchange_policy_title", length = 160)
    private String exchangePolicyTitle;

    @Column(name = "exchange_policy_description", columnDefinition = "text")
    private String exchangePolicyDescription;

    @Builder.Default
    @Column(name = "gst_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal gstPercent = new BigDecimal("18.00");

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status = Status.DRAFT;

    @Builder.Default
    @Column(name = "product_count", nullable = false)
    private int productCount = 0;

    /** Staff seats excluding the owner. Default 3; admin or paid extra-seat requests can raise this. */
    @Builder.Default
    @Column(name = "staff_seat_limit", nullable = false)
    private int staffSeatLimit = 3;

    @Column(name = "deletion_requested_at")
    private Instant deletionRequestedAt;

    @Column(name = "deletion_visible_until")
    private Instant deletionVisibleUntil;

    @Column(name = "purge_after")
    private Instant purgeAfter;

    @Column(name = "deletion_revoked_at")
    private Instant deletionRevokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public String storedPan() {
        return pan;
    }

    public String storedBankAccountNumber() {
        return bankAccountNumber;
    }

    public String getPan() {
        return StoreFieldCrypto.reveal(id, pan);
    }

    public void setPan(String pan) {
        this.pan = pan;
    }

    public String getBankAccountNumber() {
        return StoreFieldCrypto.reveal(id, bankAccountNumber);
    }

    public void setBankAccountNumber(String bankAccountNumber) {
        this.bankAccountNumber = bankAccountNumber;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        createdAt = now;
        updatedAt = now;
        protectSensitiveFields();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
        protectSensitiveFields();
    }

    private void protectSensitiveFields() {
        pan = StoreFieldCrypto.protect(id, pan);
        bankAccountNumber = StoreFieldCrypto.protect(id, bankAccountNumber);
    }

    /** Writes ciphertext into the persisted fields even when the plaintext did not change. */
    public void sealSensitiveFields() {
        protectSensitiveFields();
    }

    public enum Status {
        DRAFT, ACTIVE, SUSPENDED, CLOSING, PENDING_PURGE
    }

    /** True while CLOSING and still inside the 3-day view window. */
    public boolean isClosingVisible(Instant now) {
        return status == Status.CLOSING
                && deletionVisibleUntil != null
                && now.isBefore(deletionVisibleUntil);
    }

    public boolean isHiddenFromWorkspace(Instant now) {
        if (status == Status.PENDING_PURGE) {
            return true;
        }
        return status == Status.CLOSING
                && (deletionVisibleUntil == null || !now.isBefore(deletionVisibleUntil));
    }
}