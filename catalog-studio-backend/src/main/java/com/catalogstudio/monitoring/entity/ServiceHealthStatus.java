package com.catalogstudio.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "service_health_status")
@Getter
@Setter
public class ServiceHealthStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_name", nullable = false, unique = true, length = 64)
    private String serviceName;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "health_url", nullable = false, length = 512)
    private String healthUrl;

    @Column(name = "status", nullable = false, length = 24)
    private String status = "UNKNOWN";

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures = 0;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_up_at")
    private Instant lastUpAt;

    @Column(name = "last_down_at")
    private Instant lastDownAt;

    @Column(name = "last_alert_sent_at")
    private Instant lastAlertSentAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
