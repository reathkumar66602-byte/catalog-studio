package com.catalogstudio.referral.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "coupon_program_settings")
public class CouponProgramSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "settings_key", nullable = false, unique = true, length = 40)
    private String settingsKey;

    @Builder.Default
    @Column(name = "referral_program_enabled", nullable = false)
    private boolean referralProgramEnabled = true;

    @Builder.Default
    @Column(name = "signup_coupon_enabled", nullable = false)
    private boolean signupCouponEnabled = true;

    @Builder.Default
    @Column(name = "checkout_coupons_enabled", nullable = false)
    private boolean checkoutCouponsEnabled = true;

    @Builder.Default
    @Column(name = "landing_discounts_enabled", nullable = false)
    private boolean landingDiscountsEnabled = true;

    @Builder.Default
    @Column(name = "referral_reward_type", nullable = false, length = 20)
    private String referralRewardType = "PERCENT";

    @Builder.Default
    @Column(name = "referral_reward_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal referralRewardValue = new BigDecimal("50.00");

    @Builder.Default
    @Column(name = "referral_max_discount", precision = 10, scale = 2)
    private BigDecimal referralMaxDiscount = new BigDecimal("2000.00");

    @Column(name = "referral_expiry_days")
    private Integer referralExpiryDays;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (settingsKey == null) {
            settingsKey = "default";
        }
        if (referralRewardType == null) {
            referralRewardType = "PERCENT";
        }
        if (referralRewardValue == null) {
            referralRewardValue = new BigDecimal("50.00");
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
