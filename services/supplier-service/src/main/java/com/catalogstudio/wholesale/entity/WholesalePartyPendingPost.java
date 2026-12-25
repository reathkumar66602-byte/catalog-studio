package com.catalogstudio.wholesale.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "wholesale_party_pending_posts")
public class WholesalePartyPendingPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "party_uuid", nullable = false)
    private UUID partyUuid;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "amount_enc", columnDefinition = "text")
    private String amountEnc;

    public BigDecimal resolvedAmount() {
        if (amount != null) {
            return amount;
        }
        if (amountEnc == null || amountEnc.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(com.catalogstudio.common.crypto.AesGcm.decryptFromBase64(
                com.catalogstudio.common.crypto.DataKek.primaryKey(), amountEnc));
    }

    @Column(name = "reference_id", length = 80)
    private String referenceId;

    @Column(length = 500)
    private String note;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "applied_at")
    private Instant appliedAt;
}
