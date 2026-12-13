package com.catalogstudio.promocampaign.entity;

import com.catalogstudio.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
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
@Table(name = "promo_campaign_pricing_settings")
public class PromoCampaignPricingSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profit_percent", nullable = false, precision = 8, scale = 2)
    private BigDecimal profitPercent;

    @Column(name = "platform_fee_percent", nullable = false, precision = 8, scale = 2)
    private BigDecimal platformFeePercent;

    @Column(name = "gst_percent", precision = 8, scale = 2)
    private BigDecimal gstPercent;

    @Column(name = "minimum_charge_inr", nullable = false, precision = 12, scale = 2)
    private BigDecimal minimumChargeInr;

    /** Estimated Email provider cost per delivered message (INR). */
    @Column(name = "email_provider_cost_inr", nullable = false, precision = 10, scale = 4)
    private BigDecimal emailProviderCostInr;

    /** Estimated WhatsApp Cloud API cost per marketing conversation (INR). */
    @Column(name = "whatsapp_provider_cost_inr", nullable = false, precision = 10, scale = 4)
    private BigDecimal whatsappProviderCostInr;

    /** Estimated SMS DLT cost per promotional SMS (INR). */
    @Column(name = "sms_provider_cost_inr", nullable = false, precision = 10, scale = 4)
    private BigDecimal smsProviderCostInr;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(nullable = false)
    private boolean active;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_user_id")
    private User updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (profitPercent == null) {
            profitPercent = new BigDecimal("10.00");
        }
        if (platformFeePercent == null) {
            platformFeePercent = new BigDecimal("1.00");
        }
        if (minimumChargeInr == null) {
            minimumChargeInr = BigDecimal.ZERO;
        }
        if (emailProviderCostInr == null) {
            emailProviderCostInr = new BigDecimal("0.0500");
        }
        if (whatsappProviderCostInr == null) {
            whatsappProviderCostInr = new BigDecimal("0.9500");
        }
        if (smsProviderCostInr == null) {
            smsProviderCostInr = new BigDecimal("0.2000");
        }
        if (currency == null || currency.isBlank()) {
            currency = "INR";
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
