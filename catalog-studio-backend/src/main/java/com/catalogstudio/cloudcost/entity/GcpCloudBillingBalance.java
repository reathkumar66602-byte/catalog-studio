package com.catalogstudio.cloudcost.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "gcp_cloud_billing_balance")
@Getter
@Setter
public class GcpCloudBillingBalance {

    @Id
    private Integer id = 1;

    @Column(name = "remaining_balance", precision = 14, scale = 2)
    private BigDecimal remainingBalance;

    @Column(name = "as_of")
    private LocalDate asOf;

    @Column(name = "notes", nullable = false, columnDefinition = "TEXT")
    private String notes = "";

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
