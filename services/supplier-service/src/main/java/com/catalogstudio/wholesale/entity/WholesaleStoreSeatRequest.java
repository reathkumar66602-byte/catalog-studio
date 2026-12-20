package com.catalogstudio.wholesale.entity;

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
@Table(name = "wholesale_store_seat_requests")
public class WholesaleStoreSeatRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "requested_by", nullable = false)
    private Long requestedBy;

    @Column(name = "extra_seats", nullable = false)
    private int extraSeats;

    @Column(length = 1000)
    private String note;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status = Status.PENDING;

    @Column(name = "admin_note", length = 1000)
    private String adminNote;

    @Column(name = "amount_inr", precision = 12, scale = 2)
    private BigDecimal amountInr;

    @Column(name = "payment_order_id", length = 80)
    private String paymentOrderId;

    @Column(name = "payment_expires_at")
    private Instant paymentExpiresAt;

    @Column(name = "contacted_at")
    private Instant contactedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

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
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public boolean isOpen() {
        return status == Status.PENDING
                || status == Status.CONTACTED
                || status == Status.PAYMENT_SENT
                || status == Status.PAID;
    }

    public enum Status {
        PENDING, CONTACTED, PAYMENT_SENT, PAID, FULFILLED, REJECTED, EXPIRED
    }
}
