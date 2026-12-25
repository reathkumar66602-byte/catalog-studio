package com.catalogstudio.campaign.entity;

import com.catalogstudio.tips.entity.TipVideo;
import com.catalogstudio.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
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
@Table(name = "campaign_runs")
public class CampaignRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "campaign_type", nullable = false, length = 40)
    private NotificationTemplate.CampaignType campaignType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryChannel channel;

    @Column(name = "promo_code", length = 40)
    private String promoCode;

    /** Include users with prior SENT count for this campaign type <= this value. Null = no limit. */
    @Column(name = "max_prior_sends")
    private Integer maxPriorSends;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "triggered_by_user_id")
    private User triggeredBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RunStatus status;

    @Builder.Default
    @Column(name = "total_recipients", nullable = false)
    private int totalRecipients = 0;

    @Builder.Default
    @Column(name = "sent_count", nullable = false)
    private int sentCount = 0;

    @Builder.Default
    @Column(name = "skipped_count", nullable = false)
    private int skippedCount = 0;

    @Builder.Default
    @Column(name = "failed_count", nullable = false)
    private int failedCount = 0;

    /** Set when dispatch pauses (e.g. insufficient Zoho/Meta credits). */
    @Column(name = "pause_reason", columnDefinition = "text")
    private String pauseReason;

    @Column(columnDefinition = "text")
    private String notes;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "tip_video_id")
    private TipVideo tipVideo;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "zoho_list_key", length = 80)
    private String zohoListKey;

    @Column(name = "zoho_campaign_key", length = 80)
    private String zohoCampaignKey;

    @PrePersist
    void prePersist() {
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        if (status == null) {
            status = RunStatus.PENDING;
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public enum DeliveryChannel {
        EMAIL, WHATSAPP, BOTH
    }

    public enum RunStatus {
        PENDING, RUNNING, PAUSED, DONE, FAILED
    }
}
