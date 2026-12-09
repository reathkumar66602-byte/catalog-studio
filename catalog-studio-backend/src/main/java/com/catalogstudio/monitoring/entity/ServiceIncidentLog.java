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
@Table(name = "service_incident_log")
@Getter
@Setter
public class ServiceIncidentLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_name", nullable = false, length = 64)
    private String serviceName;

    @Column(name = "event_type", nullable = false, length = 24)
    private String eventType; // DOWN, RECOVERED, ERROR

    @Column(name = "severity", nullable = false, length = 24)
    private String severity = "CRITICAL"; // CRITICAL, WARNING, INFO

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "request_path", length = 512)
    private String requestPath;

    @Column(name = "exception_class", length = 255)
    private String exceptionClass;

    @Column(name = "stack_trace", columnDefinition = "TEXT")
    private String stackTrace;

    @Column(name = "notified_email", nullable = false)
    private boolean notifiedEmail = false;

    @Column(name = "notified_whatsapp", nullable = false)
    private boolean notifiedWhatsapp = false;

    @Column(name = "resolved", nullable = false)
    private boolean resolved = false;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
