package com.catalogstudio.integrations.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.integrations.dto.IntegrationMenuFeatureDto;
import com.catalogstudio.integrations.dto.ThirdPartyIntegrationDto;
import com.catalogstudio.integrations.dto.ThirdPartyIntegrationsDashboardDto;
import com.catalogstudio.integrations.dto.UpdateThirdPartyIntegrationRequest;
import com.catalogstudio.integrations.entity.ThirdPartyIntegration;
import com.catalogstudio.integrations.repository.ThirdPartyIntegrationRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.email.campaigns.ZohoCampaignsProperties;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ThirdPartyIntegrationService {

    private final ThirdPartyIntegrationRepository repository;
    private final CatalogStudioProperties properties;
    private final CashfreeProperties cashfreeProperties;
    private final ZohoCampaignsProperties zohoCampaignsProperties;

    @Transactional(readOnly = true)
    public ThirdPartyIntegrationsDashboardDto dashboard() {
        List<ThirdPartyIntegration> rows = repository.findByActiveTrueOrderBySortOrderAscDisplayNameAsc();
        List<ThirdPartyIntegrationDto> services = new ArrayList<>(rows.size());
        int configured = 0;
        int balanceWarning = 0;
        int balanceCritical = 0;
        int subExpiring = 0;
        int subExpired = 0;
        for (ThirdPartyIntegration row : rows) {
            ThirdPartyIntegrationDto dto = toDto(row);
            services.add(dto);
            if (dto.runtimeConfigured()) {
                configured++;
            }
            if ("WARNING".equals(dto.balanceAlert())) {
                balanceWarning++;
            } else if ("CRITICAL".equals(dto.balanceAlert())) {
                balanceCritical++;
            }
            if ("EXPIRING_SOON".equals(dto.subscriptionAlert())) {
                subExpiring++;
            } else if ("EXPIRED".equals(dto.subscriptionAlert())) {
                subExpired++;
            }
        }
        return new ThirdPartyIntegrationsDashboardDto(
                Instant.now(),
                services.size(),
                configured,
                balanceWarning,
                balanceCritical,
                subExpiring,
                subExpired,
                services);
    }

    @Transactional
    public ThirdPartyIntegrationDto update(String serviceKey, UpdateThirdPartyIntegrationRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body required");
        }
        ThirdPartyIntegration row = repository
                .findByServiceKeyAndActiveTrue(serviceKey)
                .orElseThrow(() -> ApiException.notFound("Integration not found"));

        // Full-form replace from the super-admin monitor (null clears optional fields).
        row.setWalletBalance(request.walletBalance());
        row.setWarningThreshold(request.warningThreshold());
        row.setCriticalThreshold(request.criticalThreshold());
        row.setSubscriptionEndsOn(request.subscriptionEndsOn());

        if (request.notes() != null) {
            row.setNotes(request.notes().trim());
        }
        if (request.portalUrl() != null) {
            row.setPortalUrl(request.portalUrl().trim());
        }

        row.setLastReviewedAt(Instant.now());
        row.setUpdatedByUserId(SecurityUtils.currentUserId());
        row.setUpdatedAt(Instant.now());
        repository.save(row);
        return toDto(row);
    }

    private ThirdPartyIntegrationDto toDto(ThirdPartyIntegration row) {
        RuntimeStatus runtime = resolveRuntime(row.getServiceKey());
        String balanceAlert = balanceAlert(row.getWalletBalance(), row.getWarningThreshold(), row.getCriticalThreshold());
        SubscriptionStatus sub = subscriptionStatus(row.getSubscriptionEndsOn());
        return new ThirdPartyIntegrationDto(
                row.getServiceKey(),
                row.getDisplayName(),
                row.getVendor(),
                row.getCategory(),
                row.getDescription(),
                toMenuFeatures(row.getMenuFeatures()),
                row.getMicroservices() == null ? List.of() : List.copyOf(row.getMicroservices()),
                row.getPortalUrl(),
                row.getDocsUrl(),
                runtime.configured(),
                runtime.detail(),
                row.getWalletBalance(),
                row.getWalletCurrency(),
                row.getWarningThreshold(),
                row.getCriticalThreshold(),
                balanceAlert,
                row.getSubscriptionEndsOn(),
                sub.daysUntil(),
                sub.alert(),
                row.getNotes(),
                row.getLastReviewedAt(),
                row.getUpdatedAt());
    }

    private RuntimeStatus resolveRuntime(String key) {
        return switch (key == null ? "" : key.toLowerCase(Locale.ROOT)) {
            case "openai" -> {
                boolean openai =
                        "openai".equalsIgnoreCase(blank(properties.ai().provider()))
                                && StringUtils.hasText(properties.ai().apiKey());
                yield new RuntimeStatus(
                        openai,
                        openai
                                ? "AI_PROVIDER=openai, model=" + blank(properties.ai().model())
                                : "AI_PROVIDER is not openai or AI_API_KEY missing");
            }
            case "gemini" -> {
                boolean gemini =
                        "gemini".equalsIgnoreCase(blank(properties.ai().provider()))
                                && StringUtils.hasText(properties.ai().apiKey());
                yield new RuntimeStatus(
                        gemini,
                        gemini
                                ? "AI_PROVIDER=gemini, model=" + blank(properties.ai().model())
                                : "AI_PROVIDER is not gemini or API key missing");
            }
            case "meta_whatsapp" -> {
                boolean ok = properties.whatsapp().sendEnabled()
                        && StringUtils.hasText(properties.whatsapp().apiToken())
                        && StringUtils.hasText(properties.whatsapp().fromNumber());
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "Provider=" + blank(properties.whatsapp().provider()) + " (send enabled)"
                                : "WhatsApp send disabled or token / phone-number-id missing");
            }
            case "msg91" -> {
                boolean ok = properties.sms().sendEnabled()
                        && StringUtils.hasText(properties.sms().apiToken());
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "Provider=" + blank(properties.sms().provider()) + " (send enabled)"
                                : "SMS send disabled or MSG91 token missing");
            }
            case "zeptomail" -> {
                boolean zepto = "zeptomail".equalsIgnoreCase(blank(properties.mail().provider()))
                        && StringUtils.hasText(properties.mail().zeptomailSendToken());
                yield new RuntimeStatus(
                        zepto,
                        zepto
                                ? "MAIL_PROVIDER=zeptomail"
                                : "ZeptoMail token missing or MAIL_PROVIDER≠zeptomail");
            }
            case "zoho_campaigns" -> {
                boolean ok = zohoCampaignsProperties.configured();
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "Zoho Campaigns OAuth ready"
                                : "ZOHO_CAMPAIGNS_CLIENT_ID / SECRET / REFRESH_TOKEN / TOPIC_ID missing");
            }
            case "zoho_mail" -> {
                boolean smtp = properties.mail().enabled() && properties.mail().smtpReady();
                yield new RuntimeStatus(
                        smtp,
                        smtp
                                ? "SMTP ready (" + blank(properties.mail().provider()) + ")"
                                : "Zoho/Gmail SMTP username/password missing");
            }
            case "google_maps" -> {
                boolean ok = StringUtils.hasText(properties.google().mapsApiKey());
                yield new RuntimeStatus(
                        ok,
                        ok ? "GOOGLE_MAPS_API_KEY present" : "GOOGLE_MAPS_API_KEY not set");
            }
            case "google_oauth" -> {
                boolean ok = properties.google().oauthEnabled();
                yield new RuntimeStatus(
                        ok,
                        ok ? "GOOGLE_OAUTH_CLIENT_ID present" : "GOOGLE_OAUTH_CLIENT_ID not set");
            }
            case "gcp_cloud" -> {
                boolean ok = properties.cloudCost().enabled()
                        && StringUtils.hasText(properties.cloudCost().billingAccountId());
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "Cloud cost enabled · billing "
                                        + blank(properties.cloudCost().billingAccountId())
                                : "CLOUD_COST_ENABLED=false or billing account missing");
            }
            case "cashfree" -> {
                boolean ok = cashfreeProperties.configured();
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "Env=" + blank(cashfreeProperties.env())
                                : "CASHFREE_APP_ID / SECRET missing or disabled");
            }
            case "tingily" -> {
                boolean ok = StringUtils.hasText(properties.tingily().token())
                        || (StringUtils.hasText(properties.tingily().email())
                                && StringUtils.hasText(properties.tingily().password()));
                yield new RuntimeStatus(
                        ok,
                        ok ? "Tingily credentials present" : "TINGILY_TOKEN or email/password missing");
            }
            case "meesho" -> {
                var meesho = properties.oms().meesho();
                boolean ok = meesho.enabled()
                        && (StringUtils.hasText(meesho.email()) || !meesho.preferPropertyCredentials());
                yield new RuntimeStatus(
                        ok,
                        meesho.enabled()
                                ? "MEESHO_OMS_ENABLED=true"
                                : "MEESHO_OMS_ENABLED=false");
            }
            case "flipkart" -> {
                var fk = properties.oms().flipkart();
                boolean ok = fk.enabled() && fk.configured();
                yield new RuntimeStatus(
                        ok,
                        ok ? "FLIPKART_OMS_ENABLED + app credentials" : "Flipkart OMS off or app id/secret missing");
            }
            case "amazon" -> {
                var amz = properties.oms().amazon();
                boolean ok = amz.enabled() && (amz.configured() || amz.oauthReady());
                yield new RuntimeStatus(
                        ok,
                        ok ? "Amazon SP-API configured / OAuth ready" : "Amazon OMS off or LWA credentials missing");
            }
            case "myntra" -> {
                var myntra = properties.oms().myntra();
                boolean ok = myntra.enabled() && myntra.configured();
                yield new RuntimeStatus(
                        ok,
                        ok ? "MYNTRA_OMS_ENABLED + merchant credentials" : "Myntra OMS off or merchant/secret missing");
            }
            case "shiprocket" -> {
                boolean ok = StringUtils.hasText(System.getenv("SHIPROCKET_EMAIL"))
                        && StringUtils.hasText(System.getenv("SHIPROCKET_PASSWORD"));
                yield new RuntimeStatus(
                        ok,
                        ok ? "SHIPROCKET credentials present" : "SHIPROCKET_EMAIL / PASSWORD not set");
            }
            case "delhivery" -> {
                boolean ok = StringUtils.hasText(System.getenv("DELHIVERY_API_TOKEN"));
                yield new RuntimeStatus(
                        ok,
                        ok ? "DELHIVERY_API_TOKEN present" : "DELHIVERY_API_TOKEN not set");
            }
            case "gstinapi" -> {
                var gst = properties.wholesale().gst();
                boolean ok = gst.gstinapiProvider() && gst.gstinapiConfigured();
                yield new RuntimeStatus(
                        ok,
                        ok
                                ? "WHOLESALE_GST_PROVIDER=gstinapi"
                                : "GST provider=" + gst.providerKey() + " (live key not ready)");
            }
            case "razorpay" -> new RuntimeStatus(
                    false,
                    "Stub only — Cashfree is the live payment gateway");
            default -> new RuntimeStatus(false, "Unknown integration key");
        };
    }

    static String balanceAlert(BigDecimal balance, BigDecimal warning, BigDecimal critical) {
        if (balance == null) {
            return "UNKNOWN";
        }
        if (critical != null && balance.compareTo(critical) <= 0) {
            return "CRITICAL";
        }
        if (warning != null && balance.compareTo(warning) <= 0) {
            return "WARNING";
        }
        return "OK";
    }

    static SubscriptionStatus subscriptionStatus(LocalDate endsOn) {
        if (endsOn == null) {
            return new SubscriptionStatus(null, "UNKNOWN");
        }
        long days = ChronoUnit.DAYS.between(LocalDate.now(), endsOn);
        if (days < 0) {
            return new SubscriptionStatus(days, "EXPIRED");
        }
        if (days <= 30) {
            return new SubscriptionStatus(days, "EXPIRING_SOON");
        }
        return new SubscriptionStatus(days, "OK");
    }

    private static List<IntegrationMenuFeatureDto> toMenuFeatures(List<Map<String, Object>> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<IntegrationMenuFeatureDto> out = new ArrayList<>(raw.size());
        for (Map<String, Object> item : raw) {
            if (item == null) {
                continue;
            }
            Object label = item.get("label");
            Object path = item.get("path");
            if (label == null || path == null) {
                continue;
            }
            out.add(new IntegrationMenuFeatureDto(String.valueOf(label), String.valueOf(path)));
        }
        return out;
    }

    private static String blank(String value) {
        return value == null ? "" : value.trim();
    }

    private record RuntimeStatus(boolean configured, String detail) {}

    record SubscriptionStatus(Long daysUntil, String alert) {}
}
