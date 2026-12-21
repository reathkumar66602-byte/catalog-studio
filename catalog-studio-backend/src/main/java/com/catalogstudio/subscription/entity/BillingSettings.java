package com.catalogstudio.subscription.entity;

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
@Table(name = "billing_settings")
public class BillingSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    @Column(name = "settings_key", nullable = false, unique = true, length = 40)
    private String settingsKey = "default";

    @Builder.Default
    @Column(name = "trial_days", nullable = false)
    private int trialDays = 0;

    @Builder.Default
    @Column(name = "trial_plan", nullable = false, length = 40)
    private String trialPlan = "BASIC";

    @Builder.Default
    @Column(name = "whatsapp_number", nullable = false, length = 40)
    private String whatsappNumber = "919560111849";

    @Column(name = "whatsapp_message_template", nullable = false, columnDefinition = "text")
    private String whatsappMessageTemplate;

    @Builder.Default
    @Column(name = "upi_id", nullable = false, length = 120)
    private String upiId = "catalogstudio@upi";

    @Builder.Default
    @Column(name = "payee_name", nullable = false, length = 160)
    private String payeeName = "VISHAL KUMAR MISHRA";

    @Column(name = "qr_image_url", length = 500)
    private String qrImageUrl;

    @Builder.Default
    @Column(name = "payment_provider", nullable = false, length = 40)
    private String paymentProvider = "MANUAL";

    @Column(name = "payment_instructions", nullable = false, columnDefinition = "text")
    private String paymentInstructions;

    @Builder.Default
    @Column(name = "recharge_headline", nullable = false, length = 200)
    private String rechargeHeadline = "Recharge to keep using Catalog Studio";

    @Column(name = "recharge_body", nullable = false, columnDefinition = "text")
    private String rechargeBody;

    @Builder.Default
    @Column(name = "company_legal_name", nullable = false, length = 160)
    private String companyLegalName = "Catalog Studio";

    @Builder.Default
    @Column(name = "company_gstin", nullable = false, length = 20)
    private String companyGstin = "19CMZPM0096H1ZA";

    @Builder.Default
    @Column(name = "parent_company_name", nullable = false, length = 120)
    private String parentCompanyName = "Shritaji";

    @Builder.Default
    @Column(name = "service_charge_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal serviceChargePercent = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "gst_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal gstPercent = new BigDecimal("18");

    @Builder.Default
    @Column(name = "store_staff_addon_price_inr", nullable = false, precision = 12, scale = 2)
    private BigDecimal storeStaffAddonPriceInr = new BigDecimal("499.00");

    @Builder.Default
    @Column(name = "store_staff_addon_seats", nullable = false)
    private int storeStaffAddonSeats = 3;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (settingsKey == null) {
            settingsKey = "default";
        }
        createdAt = now;
        updatedAt = now;
        applyDefaults();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
        applyDefaults();
    }

    private void applyDefaults() {
        if (trialPlan == null || trialPlan.isBlank()) {
            trialPlan = "BASIC";
        }
        if (whatsappNumber == null || whatsappNumber.isBlank()) {
            whatsappNumber = "919560111849";
        }
        if (upiId == null || upiId.isBlank()) {
            upiId = "catalogstudio@upi";
        }
        if (payeeName == null || payeeName.isBlank()) {
            payeeName = "VISHAL KUMAR MISHRA";
        }
        if (qrImageUrl == null || qrImageUrl.isBlank()) {
            qrImageUrl = "/payment-qr.jpg";
        }
        if (paymentProvider == null || paymentProvider.isBlank()) {
            paymentProvider = "MANUAL";
        }
        if (whatsappMessageTemplate == null || whatsappMessageTemplate.isBlank()) {
            whatsappMessageTemplate = "Hello Catalog Studio, I have paid for the {{plan}} plan (₹{{amount}})."
                    + " Registered email: {{email}}. Payment screenshot is attached.";
        }
        if (paymentInstructions == null || paymentInstructions.isBlank()) {
            paymentInstructions = "Scan this PhonePe QR, pay the plan amount, then send the payment screenshot on WhatsApp."
                    + " Mention your registered email ID in the same message so we can activate the correct account.";
        }
        if (rechargeHeadline == null || rechargeHeadline.isBlank()) {
            rechargeHeadline = "Recharge to keep using Catalog Studio";
        }
        if (rechargeBody == null || rechargeBody.isBlank()) {
            rechargeBody = "Your free trial has ended. Choose a plan, pay by UPI, and send the payment screenshot"
                    + " on WhatsApp with your registered email. Access is enabled after we confirm the payment.";
        }
        if (companyLegalName == null || companyLegalName.isBlank()) {
            companyLegalName = "Catalog Studio";
        }
        if (companyGstin == null || companyGstin.isBlank()) {
            companyGstin = "19CMZPM0096H1ZA";
        }
        if (parentCompanyName == null || parentCompanyName.isBlank()
                || "shirtaji".equalsIgnoreCase(parentCompanyName.trim())) {
            parentCompanyName = "Shritaji";
        }
        if (serviceChargePercent == null || serviceChargePercent.signum() < 0) {
            serviceChargePercent = BigDecimal.ZERO;
        }
        if (gstPercent == null || gstPercent.signum() < 0) {
            gstPercent = new BigDecimal("18");
        }
        if (storeStaffAddonPriceInr == null || storeStaffAddonPriceInr.signum() < 0) {
            storeStaffAddonPriceInr = new BigDecimal("499.00");
        }
        if (storeStaffAddonSeats < 1 || storeStaffAddonSeats > 50) {
            storeStaffAddonSeats = 3;
        }
        if (trialDays < 0) {
            trialDays = 0;
        }
    }
}
