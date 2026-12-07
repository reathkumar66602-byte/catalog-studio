package com.catalogstudio.campaign.entity;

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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "notification_templates")
public class NotificationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "campaign_type", nullable = false, length = 40)
    private CampaignType campaignType;

    @Column(length = 255)
    private String subject;

    @Column(name = "body_text", nullable = false, columnDefinition = "text")
    private String bodyText;

    @Column(name = "body_html", columnDefinition = "text")
    private String bodyHtml;

    /**
     * Meta Cloud API template name (or MSG91 template id when reused). When blank, env
     * {@code CATALOGSTUDIO_WHATSAPP_TEMPLATE_ALIAS} is used for WhatsApp sends.
     */
    @Column(name = "provider_template_name", length = 120)
    private String providerTemplateName;

    /** Meta template language code, e.g. {@code en} or {@code en_US}. */
    @Builder.Default
    @Column(name = "template_language", length = 16)
    private String templateLanguage = "en";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variables_json", nullable = false, columnDefinition = "jsonb")
    private List<String> variablesJson = new ArrayList<>();

    @Builder.Default
    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        if (variablesJson == null) {
            variablesJson = new ArrayList<>();
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public enum Channel {
        EMAIL, WHATSAPP
    }

    public enum CampaignType {
        NO_PURCHASE,
        TRIAL_EXPIRED,
        EXPIRING_SOON,
        PAID_ACTIVE,
        TRIAL_ACTIVE
    }
}
