-- Service health monitoring, incident/exception log, and alert configuration.

CREATE TABLE IF NOT EXISTS service_health_status (
    id BIGSERIAL PRIMARY KEY,
    service_name VARCHAR(64) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    health_url VARCHAR(512) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'UNKNOWN',
    http_status INTEGER,
    response_time_ms BIGINT,
    consecutive_failures INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    last_checked_at TIMESTAMPTZ,
    last_up_at TIMESTAMPTZ,
    last_down_at TIMESTAMPTZ,
    last_alert_sent_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS service_incident_log (
    id BIGSERIAL PRIMARY KEY,
    service_name VARCHAR(64) NOT NULL,
    event_type VARCHAR(24) NOT NULL, -- DOWN, RECOVERED, ERROR
    severity VARCHAR(24) NOT NULL DEFAULT 'CRITICAL', -- CRITICAL, WARNING, INFO
    title VARCHAR(255) NOT NULL,
    message TEXT,
    trace_id VARCHAR(64),
    request_path VARCHAR(512),
    exception_class VARCHAR(255),
    stack_trace TEXT,
    notified_email BOOLEAN NOT NULL DEFAULT FALSE,
    notified_whatsapp BOOLEAN NOT NULL DEFAULT FALSE,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_service_incident_log_created_at
    ON service_incident_log (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_service_incident_log_service_type
    ON service_incident_log (service_name, event_type, created_at DESC);

CREATE TABLE IF NOT EXISTS monitoring_alert_config (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    failure_threshold INTEGER NOT NULL DEFAULT 2,
    alert_cooldown_minutes INTEGER NOT NULL DEFAULT 30,
    error_alert_cooldown_minutes INTEGER NOT NULL DEFAULT 15,
    email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    alert_emails TEXT NOT NULL DEFAULT 'support@catalogstudio.in',
    whatsapp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    alert_whatsapp_numbers TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO monitoring_alert_config (
    id,
    enabled,
    failure_threshold,
    alert_cooldown_minutes,
    error_alert_cooldown_minutes,
    email_enabled,
    alert_emails,
    whatsapp_enabled,
    alert_whatsapp_numbers
) VALUES (
    1,
    TRUE,
    2,
    30,
    15,
    TRUE,
    'support@catalogstudio.in',
    FALSE,
    ''
) ON CONFLICT (id) DO NOTHING;
