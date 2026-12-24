package com.catalogstudio.marketplace.crypto;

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
@Table(name = "seller_data_keys")
public class SellerDataKey {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "wrapped_dek", nullable = false, columnDefinition = "text")
    private String wrappedDek;

    @Column(name = "key_version", nullable = false)
    private int keyVersion = 1;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "rotated_at")
    private Instant rotatedAt;
}
