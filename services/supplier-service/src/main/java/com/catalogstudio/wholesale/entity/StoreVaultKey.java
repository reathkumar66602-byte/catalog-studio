package com.catalogstudio.wholesale.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "store_vault_keys")
public class StoreVaultKey {

    @Id
    @Column(name = "store_id")
    private Long storeId;

    @Column(name = "kdf_salt", nullable = false, columnDefinition = "text")
    private String kdfSalt;

    @Column(name = "kdf_iterations", nullable = false)
    private int kdfIterations = 210_000;

    @Column(name = "wrapped_dek", nullable = false, columnDefinition = "text")
    private String wrappedDek;

    @Column(name = "key_version", nullable = false)
    private int keyVersion = 1;

    @Column(name = "sealing_enabled", nullable = false)
    private boolean sealingEnabled;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "rotated_at")
    private Instant rotatedAt;

    @Column(name = "rotation_required", nullable = false)
    private boolean rotationRequired;

    @Column(name = "rotation_reason", length = 80)
    private String rotationReason;
}
