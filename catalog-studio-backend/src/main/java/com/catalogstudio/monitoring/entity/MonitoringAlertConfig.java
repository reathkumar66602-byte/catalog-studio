package com.catalogstudio.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "monitoring_alert_config")
@Getter
@Setter
public class MonitoringAlertConfig {

    @Id
    private Integer id = 1;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "failure_threshold", nullable = false)
    private int failureThreshold = 2;

    @Column(name = "alert_cooldown_minutes", nullable = false)
    private int alertCooldownMinutes = 30;

    @Column(name = "error_alert_cooldown_minutes", nullable = false)
    private int errorAlertCooldownMinutes = 15;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = true;

    @Column(name = "alert_emails", nullable = false, columnDefinition = "TEXT")
    private String alertEmails = "support@catalogstudio.in";

    @Column(name = "whatsapp_enabled", nullable = false)
    private boolean whatsappEnabled = false;

    @Column(name = "alert_whatsapp_numbers", nullable = false, columnDefinition = "TEXT")
    private String alertWhatsappNumbers = "";

    @Column(name = "muted_services", nullable = false, columnDefinition = "TEXT")
    private String mutedServices = "meesho-browser-worker";

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
