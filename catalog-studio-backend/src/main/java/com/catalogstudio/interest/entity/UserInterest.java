package com.catalogstudio.interest.entity;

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
import jakarta.persistence.UniqueConstraint;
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
@Table(
        name = "user_interests",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "interest_id", "source"}))
public class UserInterest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interest_id", nullable = false)
    private InterestCategory interest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Source source;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal score;

    @Column(name = "first_observed_at", nullable = false)
    private Instant firstObservedAt;

    @Column(name = "last_observed_at", nullable = false)
    private Instant lastObservedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (source == null) {
            source = Source.PROFILE;
        }
        if (score == null) {
            score = BigDecimal.ONE;
        }
        if (firstObservedAt == null) {
            firstObservedAt = now;
        }
        if (lastObservedAt == null) {
            lastObservedAt = now;
        }
    }

    @PreUpdate
    void preUpdate() {
        lastObservedAt = Instant.now();
    }

    public enum Source {
        REGISTRATION, PROFILE, PURCHASE, WISHLIST, BROWSE, SEARCH, ADMIN
    }
}
