package com.catalogstudio.monitoring.service;

import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.monitoring.entity.MonitoringAlertConfig;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitoringAlertDispatcher {

    private static final DateTimeFormatter IST_FORMATTER = DateTimeFormatter
            .ofPattern("dd MMM yyyy, hh:mm:ss a 'IST'")
            .withZone(ZoneId.of("Asia/Kolkata"));

    private final MailDispatchService mailDispatchService;
    private final WhatsAppOutboundService whatsAppOutboundService;

    public record DispatchResult(boolean emailSent, boolean whatsappSent, String summary) {}

    public DispatchResult dispatch(
            MonitoringAlertConfig config,
            String severity,
            String serviceName,
            String title,
            String details
    ) {
        if (config == null || !config.isEnabled()) {
            return new DispatchResult(false, false, "Monitoring alerts are disabled");
        }

        String timestamp = IST_FORMATTER.format(Instant.now());
        String subject = "[Catalog Studio " + severity + "] " + title;
        String textBody = "Service: " + serviceName + "\n"
                + "Severity: " + severity + "\n"
                + "Time: " + timestamp + "\n\n"
                + (details == null ? "" : details);

        String htmlBody = buildHtml(severity, serviceName, title, timestamp, details);

        boolean anyEmailSent = false;
        if (config.isEmailEnabled()) {
            for (String email : splitCsv(config.getAlertEmails())) {
                try {
                    if (mailDispatchService.sendHtml(email, subject, htmlBody, textBody)) {
                        anyEmailSent = true;
                    }
                } catch (Exception ex) {
                    log.warn("Failed to send monitoring email to {}: {}", email, ex.getMessage());
                }
            }
        }

        boolean anyWhatsappSent = false;
        if (config.isWhatsappEnabled() && whatsAppOutboundService.configured()) {
            String waMessage = "[Catalog Studio " + severity + "] " + title
                    + " | Service: " + serviceName
                    + " | " + truncate(details == null ? "" : details.replace("\n", " "), 320);
            for (String mobile : splitCsv(config.getAlertWhatsappNumbers())) {
                try {
                    String err = whatsAppOutboundService.sendText(mobile, waMessage);
                    if (err == null) {
                        anyWhatsappSent = true;
                    } else {
                        log.warn("WhatsApp alert skipped/failed for {}: {}", mobile, err);
                    }
                } catch (Exception ex) {
                    log.warn("Failed to send monitoring WhatsApp to {}: {}", mobile, ex.getMessage());
                }
            }
        }

        String summary = "email=" + anyEmailSent + ", whatsapp=" + anyWhatsappSent;
        return new DispatchResult(anyEmailSent, anyWhatsappSent, summary);
    }

    private static List<String> splitCsv(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,;\\s]+"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
    }

    private static String buildHtml(String severity, String serviceName, String title, String timestamp, String details) {
        String badgeColor = switch (severity == null ? "" : severity.toUpperCase()) {
            case "CRITICAL" -> "#dc2626";
            case "WARNING" -> "#d97706";
            case "INFO", "RECOVERED" -> "#16a34a";
            default -> "#2563eb";
        };
        String safeDetails = escapeHtml(details == null ? "" : details).replace("\n", "<br/>");
        return "<div style='font-family:Segoe UI,Arial,sans-serif;max-width:640px;margin:0 auto;border:1px solid #e5e7eb;border-radius:10px;overflow:hidden'>"
                + "<div style='background:" + badgeColor + ";color:#fff;padding:16px 20px'>"
                + "<div style='font-size:12px;letter-spacing:0.06em;text-transform:uppercase;opacity:0.9'>Catalog Studio Monitoring</div>"
                + "<div style='font-size:18px;font-weight:700;margin-top:4px'>" + escapeHtml(title) + "</div>"
                + "</div>"
                + "<div style='padding:20px;color:#111827;font-size:14px;line-height:1.6'>"
                + "<p style='margin:0 0 8px'><strong>Service:</strong> " + escapeHtml(serviceName) + "</p>"
                + "<p style='margin:0 0 8px'><strong>Severity:</strong> " + escapeHtml(severity) + "</p>"
                + "<p style='margin:0 0 16px'><strong>Time:</strong> " + escapeHtml(timestamp) + "</p>"
                + "<div style='background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:12px;font-family:Consolas,monospace;font-size:12px;white-space:pre-wrap;word-break:break-word'>"
                + safeDetails
                + "</div>"
                + "</div>"
                + "</div>";
    }

    private static String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
