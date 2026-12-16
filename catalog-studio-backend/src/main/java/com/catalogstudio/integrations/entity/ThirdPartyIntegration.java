package com.catalogstudio.integrations.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "third_party_integration")
@Getter
@Setter
public class ThirdPartyIntegration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_key", nullable = false, unique = true, length = 64)
    private String serviceKey;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "vendor", nullable = false, length = 120)
    private String vendor;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description = "";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "menu_features", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> menuFeatures = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "microservices", nullable = false, columnDefinition = "jsonb")
    private List<String> microservices = new ArrayList<>();

    @Column(name = "portal_url", nullable = false, length = 512)
    private String portalUrl = "";

    @Column(name = "docs_url", nullable = false, length = 512)
    private String docsUrl = "";

    @Column(name = "wallet_balance", precision = 14, scale = 2)
    private BigDecimal walletBalance;

    @Column(name = "wallet_currency", nullable = false, length = 8)
    private String walletCurrency = "INR";

    @Column(name = "warning_threshold", precision = 14, scale = 2)
    private BigDecimal warningThreshold;

    @Column(name = "critical_threshold", precision = 14, scale = 2)
    private BigDecimal criticalThreshold;

    @Column(name = "subscription_ends_on")
    private LocalDate subscriptionEndsOn;

    @Column(name = "notes", nullable = false, columnDefinition = "TEXT")
    private String notes = "";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 100;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
