package com.catalogstudio.monitoring.service;

import com.catalogstudio.monitoring.entity.MonitoringAlertConfig;
import com.catalogstudio.monitoring.entity.ServiceHealthStatus;
import com.catalogstudio.monitoring.entity.ServiceIncidentLog;
import com.catalogstudio.monitoring.repository.MonitoringAlertConfigRepository;
import com.catalogstudio.monitoring.repository.ServiceHealthStatusRepository;
import com.catalogstudio.monitoring.repository.ServiceIncidentLogRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceMonitoringService {

    private final ServiceHealthStatusRepository healthRepository;
    private final ServiceIncidentLogRepository incidentRepository;
    private final MonitoringAlertConfigRepository configRepository;
    private final MonitoringAlertDispatcher alertDispatcher;

    @Value("${catalogstudio.monitoring.enabled:true}")
    private boolean monitoringEnabled;

    @Value("${catalogstudio.monitoring.supplier-health-url:http://supplier-service:8081/actuator/health}")
    private String supplierHealthUrl;

    @Value("${catalogstudio.monitoring.support-health-url:http://support-service:8083/actuator/health}")
    private String supportHealthUrl;

    @Value("${catalogstudio.monitoring.gateway-health-url:http://api-gateway:8080/actuator/health}")
    private String gatewayHealthUrl;

    @Value("${catalogstudio.monitoring.billing-ledger-health-url:http://billing-ledger-service:8084/actuator/health}")
    private String billingLedgerHealthUrl;

    @Value("${catalogstudio.monitoring.catalog-search-health-url:http://catalog-search-service:8085/actuator/health}")
    private String catalogSearchHealthUrl;

    @Value("${catalogstudio.monitoring.labels-pdf-health-url:http://labels-pdf-service:8092/health}")
    private String labelsPdfHealthUrl;

    @Value("${catalogstudio.monitoring.meesho-browser-health-url:}")
    private String meeshoBrowserHealthUrl;

    @Value("${catalogstudio.oms.meesho.browser-worker-url:http://meesho-browser-worker:8091}")
    private String meeshoBrowserWorkerUrl;

    @Value("${server.port:8082}")
    private String platformPort;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ConcurrentHashMap<String, Instant> errorAlertCooldownMap = new ConcurrentHashMap<>();

    public record MonitoredTarget(String serviceName, String displayName, String healthUrl) {}

    public record ErrorReportPayload(
            String serviceName,
            String traceId,
            String requestPath,
            String exceptionClass,
            String message,
            String stackTrace
    ) {}

    private List<MonitoredTarget> targets() {
        List<MonitoredTarget> monitored = new ArrayList<>();
        monitored.add(new MonitoredTarget("platform-api", "Platform API", "http://127.0.0.1:" + platformPort + "/actuator/health"));
        monitored.add(new MonitoredTarget("supplier-service", "Supplier Service", supplierHealthUrl));
        monitored.add(new MonitoredTarget("support-service", "Support Service", supportHealthUrl));
        monitored.add(new MonitoredTarget("api-gateway", "API Gateway", gatewayHealthUrl));
        monitored.add(new MonitoredTarget("billing-ledger-service", "Billing Ledger Service", billingLedgerHealthUrl));
        monitored.add(new MonitoredTarget("catalog-search-service", "Catalog Search Service", catalogSearchHealthUrl));
        monitored.add(new MonitoredTarget("labels-pdf-service", "Labels PDF Service", labelsPdfHealthUrl));
        String meeshoHealth = resolveMeeshoHealthUrl();
        if (StringUtils.hasText(meeshoHealth)) {
            monitored.add(new MonitoredTarget("meesho-browser-worker", "Meesho Browser Worker", meeshoHealth));
        }
        return monitored;
    }

    private String resolveMeeshoHealthUrl() {
        if (StringUtils.hasText(meeshoBrowserHealthUrl)) {
            return meeshoBrowserHealthUrl.trim();
        }
        if (!StringUtils.hasText(meeshoBrowserWorkerUrl)) {
            return "";
        }
        String base = meeshoBrowserWorkerUrl.trim().replaceAll("/+$", "");
        if (base.endsWith("/actuator/health") || base.endsWith("/health")) {
            return base;
        }
        return base + "/actuator/health";
    }

    @Scheduled(fixedDelayString = "${catalogstudio.monitoring.poll-ms:60000}", initialDelayString = "45000")
    public void scheduledHealthCheck() {
        if (!monitoringEnabled) {
            return;
        }
        try {
            checkAllServices();
        } catch (Exception ex) {
            log.warn("Scheduled health check failed: {}", ex.getMessage());
        }
    }

    public List<ServiceHealthStatus> checkAllServices() {
        MonitoringAlertConfig config = getOrCreateConfig();
        for (MonitoredTarget target : targets()) {
            checkSingleService(target, config);
        }
        return healthRepository.findAllByOrderByServiceNameAsc();
    }

    protected void checkSingleService(MonitoredTarget target, MonitoringAlertConfig config) {
        ServiceHealthStatus row = healthRepository.findByServiceName(target.serviceName())
                .orElseGet(() -> {
                    ServiceHealthStatus s = new ServiceHealthStatus();
                    s.setServiceName(target.serviceName());
                    s.setDisplayName(target.displayName());
                    s.setHealthUrl(target.healthUrl());
                    s.setStatus("UNKNOWN");
                    return s;
                });

        row.setDisplayName(target.displayName());
        row.setHealthUrl(target.healthUrl());

        Instant now = Instant.now();
        long startNanos = System.nanoTime();
        boolean up = false;
        Integer httpStatus = null;
        String errorDetail = null;

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(target.healthUrl()))
                    .timeout(Duration.ofSeconds(6))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            httpStatus = response.statusCode();
            String body = response.body() == null ? "" : response.body();
            if (httpStatus >= 200 && httpStatus < 300 && !body.contains("\"status\":\"DOWN\"")) {
                up = true;
            } else {
                errorDetail = "HTTP " + httpStatus + (body.isBlank() ? "" : " - " + truncate(body, 300));
            }
        } catch (Exception ex) {
            errorDetail = ex.getClass().getSimpleName() + ": " + (ex.getMessage() == null ? "Connection failed" : ex.getMessage());
        }

        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        String previousStatus = row.getStatus();

        row.setLastCheckedAt(now);
        row.setUpdatedAt(now);
        row.setHttpStatus(httpStatus);
        row.setResponseTimeMs(elapsedMs);

        if (up) {
            row.setStatus("UP");
            row.setConsecutiveFailures(0);
            row.setLastError(null);
            row.setLastUpAt(now);

            if ("DOWN".equalsIgnoreCase(previousStatus)) {
                String downtimeNote = row.getLastDownAt() != null
                        ? "Service recovered after being down since " + row.getLastDownAt()
                        : "Service is back UP.";
                MonitoringAlertDispatcher.DispatchResult dispatch = dispatchUnlessMuted(
                        config,
                        target.serviceName(),
                        "RECOVERED",
                        target.displayName(),
                        target.displayName() + " is BACK UP",
                        downtimeNote + "\nHealth URL: " + target.healthUrl() + "\nResponse time: " + elapsedMs + " ms"
                );
                ServiceIncidentLog incident = new ServiceIncidentLog();
                incident.setServiceName(target.serviceName());
                incident.setEventType("RECOVERED");
                incident.setSeverity("INFO");
                incident.setTitle(target.displayName() + " recovered");
                incident.setMessage(downtimeNote);
                incident.setNotifiedEmail(dispatch.emailSent());
                incident.setNotifiedWhatsapp(dispatch.whatsappSent());
                incident.setResolved(true);
                incident.setResolvedAt(now);
                incident.setCreatedAt(now);
                incidentRepository.save(incident);
            }
        } else {
            int failures = row.getConsecutiveFailures() + 1;
            row.setConsecutiveFailures(failures);
            row.setLastError(errorDetail);

            int threshold = Math.max(1, config.getFailureThreshold());
            if (failures >= threshold) {
                if (!"DOWN".equalsIgnoreCase(previousStatus)) {
                    row.setLastDownAt(now);
                }
                row.setStatus("DOWN");

                boolean cooldownPassed = row.getLastAlertSentAt() == null
                        || row.getLastAlertSentAt().isBefore(now.minus(Math.max(1, config.getAlertCooldownMinutes()), ChronoUnit.MINUTES));

                if (cooldownPassed) {
                    String details = "Health check failed " + failures + " consecutive time(s).\n"
                            + "URL: " + target.healthUrl() + "\n"
                            + "Error: " + errorDetail;
                    MonitoringAlertDispatcher.DispatchResult dispatch = dispatchUnlessMuted(
                            config,
                            target.serviceName(),
                            "CRITICAL",
                            target.displayName(),
                            target.displayName() + " is DOWN",
                            details
                    );
                    row.setLastAlertSentAt(now);

                    ServiceIncidentLog incident = new ServiceIncidentLog();
                    incident.setServiceName(target.serviceName());
                    incident.setEventType("DOWN");
                    incident.setSeverity("CRITICAL");
                    incident.setTitle(target.displayName() + " is DOWN");
                    incident.setMessage(details);
                    incident.setNotifiedEmail(dispatch.emailSent());
                    incident.setNotifiedWhatsapp(dispatch.whatsappSent());
                    incident.setCreatedAt(now);
                    incidentRepository.save(incident);
                }
            } else {
                row.setStatus("DEGRADED");
            }
        }

        healthRepository.save(row);
    }

    public void recordError(ErrorReportPayload payload) {
        if (payload == null) {
            return;
        }
        String serviceName = StringUtils.hasText(payload.serviceName()) ? payload.serviceName().trim() : "unknown-service";
        String exceptionClass = StringUtils.hasText(payload.exceptionClass()) ? payload.exceptionClass().trim() : "Exception";
        String requestPath = payload.requestPath() == null ? "" : payload.requestPath().trim();
        String message = payload.message() == null ? "" : payload.message();

        Instant now = Instant.now();
        MonitoringAlertConfig config = getOrCreateConfig();

        String dedupeKey = serviceName + "|" + exceptionClass + "|" + requestPath;
        Instant lastAlert = errorAlertCooldownMap.get(dedupeKey);
        int cooldownMinutes = Math.max(1, config.getErrorAlertCooldownMinutes());
        boolean shouldNotify = config.isEnabled()
                && !isServiceMuted(config, serviceName)
                && (lastAlert == null || lastAlert.isBefore(now.minus(cooldownMinutes, ChronoUnit.MINUTES)));

        boolean emailSent = false;
        boolean whatsappSent = false;

        if (shouldNotify) {
            errorAlertCooldownMap.put(dedupeKey, now);
            String shortEx = exceptionClass.contains(".")
                    ? exceptionClass.substring(exceptionClass.lastIndexOf('.') + 1)
                    : exceptionClass;
            String title = serviceName + " threw " + shortEx;
            String details = "Path: " + requestPath + "\n"
                    + "Trace ID: " + (payload.traceId() == null ? "-" : payload.traceId()) + "\n"
                    + "Exception: " + exceptionClass + "\n"
                    + "Message: " + truncate(message, 600);
            MonitoringAlertDispatcher.DispatchResult dispatch = alertDispatcher.dispatch(
                    config,
                    "CRITICAL",
                    serviceName,
                    title,
                    details
            );
            emailSent = dispatch.emailSent();
            whatsappSent = dispatch.whatsappSent();
        }

        ServiceIncidentLog incident = new ServiceIncidentLog();
        incident.setServiceName(serviceName);
        incident.setEventType("ERROR");
        incident.setSeverity("CRITICAL");
        incident.setTitle(truncate(serviceName + ": " + exceptionClass, 250));
        incident.setMessage(truncate(message, 2000));
        incident.setTraceId(truncate(payload.traceId(), 64));
        incident.setRequestPath(truncate(requestPath, 500));
        incident.setExceptionClass(truncate(exceptionClass, 250));
        incident.setStackTrace(truncate(payload.stackTrace(), 6000));
        incident.setNotifiedEmail(emailSent);
        incident.setNotifiedWhatsapp(whatsappSent);
        incident.setCreatedAt(now);
        incidentRepository.save(incident);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        List<ServiceHealthStatus> services = healthRepository.findAllByOrderByServiceNameAsc();
        MonitoringAlertConfig config = getOrCreateConfig();
        long downCount = services.stream().filter(s -> "DOWN".equalsIgnoreCase(s.getStatus())).count();
        long openIncidents = incidentRepository.countByResolvedFalseAndEventTypeIn(List.of("DOWN", "ERROR"));
        long errorsLast24h = incidentRepository.countByEventTypeAndCreatedAtAfter(
                "ERROR", Instant.now().minus(24, ChronoUnit.HOURS));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("services", services);
        result.put("downCount", downCount);
        result.put("openIncidents", openIncidents);
        result.put("errorsLast24h", errorsLast24h);
        result.put("config", config);
        return result;
    }

    @Transactional(readOnly = true)
    public Page<ServiceIncidentLog> incidents(String eventType, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        if (StringUtils.hasText(eventType) && !"ALL".equalsIgnoreCase(eventType)) {
            return incidentRepository.findByEventTypeOrderByCreatedAtDesc(eventType.trim().toUpperCase(), pageable);
        }
        return incidentRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    @Transactional
    public ServiceIncidentLog resolveIncident(Long id) {
        ServiceIncidentLog incident = incidentRepository.findById(id)
                .orElseThrow(() -> com.catalogstudio.common.exception.ApiException.notFound("Incident not found"));
        incident.setResolved(true);
        incident.setResolvedAt(Instant.now());
        return incidentRepository.save(incident);
    }

    @Transactional
    public MonitoringAlertConfig updateConfig(MonitoringAlertConfig incoming) {
        MonitoringAlertConfig current = getOrCreateConfig();
        current.setEnabled(incoming.isEnabled());
        current.setFailureThreshold(Math.max(1, Math.min(10, incoming.getFailureThreshold())));
        current.setAlertCooldownMinutes(Math.max(1, Math.min(1440, incoming.getAlertCooldownMinutes())));
        current.setErrorAlertCooldownMinutes(Math.max(1, Math.min(1440, incoming.getErrorAlertCooldownMinutes())));
        current.setEmailEnabled(incoming.isEmailEnabled());
        current.setAlertEmails(incoming.getAlertEmails() == null ? "" : incoming.getAlertEmails().trim());
        current.setWhatsappEnabled(incoming.isWhatsappEnabled());
        current.setAlertWhatsappNumbers(incoming.getAlertWhatsappNumbers() == null ? "" : incoming.getAlertWhatsappNumbers().trim());
        if (incoming.getMutedServices() != null) {
            current.setMutedServices(normalizeMutedServices(incoming.getMutedServices()));
        }
        current.setUpdatedAt(Instant.now());
        return configRepository.save(current);
    }

    public MonitoringAlertDispatcher.DispatchResult sendTestAlert() {
        MonitoringAlertConfig config = getOrCreateConfig();
        return alertDispatcher.dispatch(
                config,
                "INFO",
                "platform-api",
                "Test Alert from Catalog Studio Monitoring",
                "This is a test notification to confirm your Email and WhatsApp alert channels are working."
        );
    }

    public MonitoringAlertConfig getOrCreateConfig() {
        return configRepository.findById(1).orElseGet(() -> {
            MonitoringAlertConfig cfg = new MonitoringAlertConfig();
            cfg.setId(1);
            return configRepository.save(cfg);
        });
    }

    private MonitoringAlertDispatcher.DispatchResult dispatchUnlessMuted(
            MonitoringAlertConfig config,
            String serviceName,
            String severity,
            String displayName,
            String title,
            String details
    ) {
        if (isServiceMuted(config, serviceName)) {
            log.info("Monitoring alert muted for service {}", serviceName);
            return new MonitoringAlertDispatcher.DispatchResult(false, false, "Alerts muted for " + serviceName);
        }
        return alertDispatcher.dispatch(config, severity, displayName, title, details);
    }

    public static boolean isServiceMuted(MonitoringAlertConfig config, String serviceName) {
        if (config == null || !StringUtils.hasText(serviceName) || !StringUtils.hasText(config.getMutedServices())) {
            return false;
        }
        String needle = serviceName.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(config.getMutedServices().split("[,;\\s]+"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .anyMatch(needle::equals);
    }

    public static String normalizeMutedServices(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String normalized = Arrays.stream(raw.split("[,;\\s]+"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> value.matches("[a-z0-9._-]{1,64}"))
                .distinct()
                .reduce((left, right) -> left + "," + right)
                .orElse("");
        return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
