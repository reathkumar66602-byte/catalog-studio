package com.catalogstudio.wholesale.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "store_vault_break_glass")
public class StoreVaultBreakGlass {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "grant_hash", nullable = false, length = 64)
    private String grantHash;

    @Column(name = "kdf_salt", nullable = false, columnDefinition = "text")
    private String kdfSalt;

    @Column(name = "kdf_iterations", nullable = false)
    private int kdfIterations = 210_000;

    @Column(name = "wrapped_dek", nullable = false, columnDefinition = "text")
    private String wrappedDek;

    @Column(name = "issued_by", nullable = false)
    private Long issuedBy;

    @Column(name = "ticket_ref", length = 80)
    private String ticketRef;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "redeemed_by")
    private Long redeemedBy;

    @Column(name = "redeemed_at")
    private Instant redeemedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
