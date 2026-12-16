package com.catalogstudio.promocampaign.entity;

import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.IntervalClass;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Kind;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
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
@Table(name = "promo_campaign_requests")
public class PromoCampaignRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_user_id", nullable = false)
    private User requester;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Kind kind;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(length = 200)
    private String name;

    @Column(length = 120)
    private String objective;

    @Column(name = "promotional_title", length = 240)
    private String promotionalTitle;

    @Column(name = "short_description", length = 500)
    private String shortDescription;

    /** CONTENT or LINK — India DLT approved promo shell when SMS channel is selected. */
    @Column(name = "sms_template_shape", length = 16)
    private String smsTemplateShape;

    /** Product name for CONTENT/LINK DLT shell wholesale {#var#} slot (max 30). */
    @Column(name = "sms_greeting", length = 30)
    private String smsGreeting;

    @Column(name = "landing_page_url", length = 1000)
    private String landingPageUrl;

    @Column(name = "cta_text", length = 120)
    private String ctaText;

    @Column(length = 64)
    private String timezone;

    @Column(name = "start_at")
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    private Integer priority;

    @Column(name = "coupon_code", length = 80)
    private String couponCode;

    @Column(name = "discount_details", columnDefinition = "text")
    private String discountDetails;

    @Column(name = "recipient_limit")
    private Integer recipientLimit;

    @Column(name = "registration_sort", length = 32)
    private String registrationSort;

    @Column(name = "registered_from")
    private Instant registeredFrom;

    @Column(name = "registered_to")
    private Instant registeredTo;

    @Column(name = "mid_join_date")
    private Instant midJoinDate;

    @Column(name = "interest_match_mode", length = 8)
    private String interestMatchMode;

    @Column(name = "account_types_csv", length = 200)
    private String accountTypesCsv;

    @Column(name = "states_csv", length = 1000)
    private String statesCsv;

    @Column(name = "cities_csv", length = 1000)
    private String citiesCsv;

    @Column(name = "countries_csv", length = 400)
    private String countriesCsv;

    @Column(name = "interest_ids_csv", length = 2000)
    private String interestIdsCsv;

    /** FILTER = demographic filters; SELECTED = explicit target_user_ids. */
    @Builder.Default
    @Column(name = "audience_mode", nullable = false, length = 16)
    private String audienceMode = "FILTER";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "target_user_ids", nullable = false, columnDefinition = "jsonb")
    private List<Long> targetUserIds = new ArrayList<>();

    @Column(name = "channels_csv", nullable = false, length = 80)
    private String channelsCsv;

    @Column(name = "audience_band", nullable = false, length = 20)
    private String audienceBand;

    @Column(name = "recurrence_count", nullable = false)
    private int recurrenceCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "interval_class", nullable = false, length = 32)
    private IntervalClass intervalClass;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private RequestStatus status;

    @Column(name = "platform_cost_inr", precision = 12, scale = 2)
    private BigDecimal platformCostInr;

    @Column(name = "profit_inr", precision = 12, scale = 2)
    private BigDecimal profitInr;

    @Column(name = "platform_fee_inr", precision = 12, scale = 2)
    private BigDecimal platformFeeInr;

    @Column(name = "gst_inr", precision = 12, scale = 2)
    private BigDecimal gstInr;

    @Column(name = "payable_inr", precision = 12, scale = 2)
    private BigDecimal payableInr;

    @Column(name = "gst_rate", precision = 6, scale = 2)
    private BigDecimal gstRate;

    @Column(name = "rate_card_version", length = 40)
    private String rateCardVersion;

    @Column(name = "quoted_at")
    private Instant quotedAt;

    @Column(name = "reject_reason", columnDefinition = "text")
    private String rejectReason;

    @Column(name = "review_comment", columnDefinition = "text")
    private String reviewComment;

    @Column(name = "estimated_audience")
    private Integer estimatedAudience;

    @Column(name = "audience_confirmed_at")
    private Instant audienceConfirmedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (uuid == null) {
            uuid = UUID.randomUUID();
        }
        if (status == null) {
            status = RequestStatus.DRAFT;
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "Asia/Kolkata";
        }
        if (priority == null) {
            priority = 0;
        }
        if (registrationSort == null || registrationSort.isBlank()) {
            registrationSort = "NEWEST_FIRST";
        }
        if (interestMatchMode == null || interestMatchMode.isBlank()) {
            interestMatchMode = "OR";
        }
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
