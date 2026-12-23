package com.catalogstudio.site.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.email.dto.MailIdentity;
import com.catalogstudio.email.service.MailIdentityService;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.site.dto.EnquiryInboxResponse;
import com.catalogstudio.site.dto.EnquiryInboxResponse.EnquiryCounts;
import com.catalogstudio.site.dto.EnquiryReplyRequest;
import com.catalogstudio.site.dto.EnquiryRequest;
import com.catalogstudio.site.dto.EnquiryStatusRequest;
import com.catalogstudio.site.dto.SitePublicResponse;
import com.catalogstudio.site.dto.SitePublicResponse.AdminSiteBundle;
import com.catalogstudio.site.dto.SitePublicResponse.Branding;
import com.catalogstudio.site.dto.SitePublicResponse.EnquiryAck;
import com.catalogstudio.site.dto.SitePublicResponse.EnquiryAdminResponse;
import com.catalogstudio.site.dto.SitePublicResponse.EnquiryForm;
import com.catalogstudio.site.dto.SitePublicResponse.SiteSettingsResponse;
import com.catalogstudio.site.dto.SitePublicResponse.Support;
import com.catalogstudio.site.dto.SiteSettingsRequest;
import com.catalogstudio.site.entity.Enquiry;
import com.catalogstudio.site.entity.SiteSettings;
import com.catalogstudio.site.repository.EnquiryRepository;
import com.catalogstudio.site.repository.SiteSettingsRepository;
import com.catalogstudio.subscription.service.BillingSettingsService;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class SiteService {

    private static final String DEFAULT_KEY = "default";
    private static final Set<String> ENQUIRY_STATUSES = Set.of("NEW", "READ", "REPLIED", "ARCHIVED");

    private final SiteSettingsRepository settingsRepository;
    private final EnquiryRepository enquiryRepository;
    private final TemplatedEmailService templatedEmailService;
    private final MailIdentityService mailIdentityService;
    private final BillingSettingsService billingSettingsService;

    @Transactional(readOnly = true)
    public SitePublicResponse getPublicSite() {
        SiteSettings settings = currentSettings();
        return new SitePublicResponse(
                toBranding(settings),
                new Support(settings.getSupportEmail(), settings.getSupportPhone(), billingSettingsService.resolvedWhatsappNumber()),
                new EnquiryForm(settings.isEnquiryEnabled(), settings.getEnquiryIntro(), settings.getEnquirySuccessMessage())
        );
    }

    @Transactional
    public EnquiryAck submitEnquiry(EnquiryRequest request) {
        SiteSettings settings = currentSettings();
        if (!settings.isEnquiryEnabled()) {
            throw ApiException.badRequest("Enquiry form is currently disabled");
        }
        Enquiry enquiry = enquiryRepository.save(Enquiry.builder()
                .name(request.name().trim())
                .email(request.email().trim().toLowerCase(Locale.ROOT))
                .phone(trimToNull(request.phone()))
                .storeName(trimToNull(request.storeName()))
                .subject(trimToNull(request.subject()))
                .message(request.message().trim())
                .status("NEW")
                .build());
        Map<String, String> mailVars = enquiryMailVars(enquiry);
        String fallbackInbox = settings.getSupportEmail();
        queueEnquiryEmails(fallbackInbox, enquiry.getEmail(), mailVars);
        String message = StringUtils.hasText(settings.getEnquirySuccessMessage())
                ? settings.getEnquirySuccessMessage()
                : "Thanks. We received your enquiry.";
        return new EnquiryAck(enquiry.getUuid(), message);
    }

    @Transactional(readOnly = true)
    public AdminSiteBundle adminBundle() {
        return new AdminSiteBundle(
                toSettingsResponse(currentSettings()),
                List.of()
        );
    }

    @Transactional(readOnly = true)
    public EnquiryInboxResponse listEnquiries(String status, String query, int page, int size) {
        String normalizedStatus = normalizeInboxStatus(status);
        String q = sanitizeSearch(query);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Enquiry> result;
        if (q == null && normalizedStatus == null) {
            result = enquiryRepository.findAllByOrderByCreatedAtDesc(pageable);
        } else if (q == null) {
            result = enquiryRepository.findByStatusOrderByCreatedAtDesc(normalizedStatus, pageable);
        } else {
            result = enquiryRepository.searchInbox(
                    normalizedStatus == null ? "" : normalizedStatus,
                    q,
                    pageable
            );
        }
        List<EnquiryAdminResponse> content = result.getContent().stream().map(this::toEnquiryAdmin).toList();
        return new EnquiryInboxResponse(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                enquiryCounts()
        );
    }

    private EnquiryCounts enquiryCounts() {
        long newCount = 0;
        long readCount = 0;
        long repliedCount = 0;
        long archivedCount = 0;
        for (Object[] row : enquiryRepository.countGroupedByStatus()) {
            String status = row[0] == null ? "" : String.valueOf(row[0]);
            long count = row[1] instanceof Number number ? number.longValue() : 0L;
            switch (status) {
                case "NEW" -> newCount = count;
                case "READ" -> readCount = count;
                case "REPLIED" -> repliedCount = count;
                case "ARCHIVED" -> archivedCount = count;
                default -> {
                }
            }
        }
        return new EnquiryCounts(newCount + readCount + repliedCount + archivedCount, newCount, readCount, repliedCount, archivedCount);
    }

    private static String normalizeInboxStatus(String status) {
        if (!StringUtils.hasText(status) || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!ENQUIRY_STATUSES.contains(upper)) {
            throw ApiException.badRequest("Invalid enquiry status");
        }
        return upper;
    }

    private static String sanitizeSearch(String query) {
        if (!StringUtils.hasText(query)) {
            return null;
        }
        String trimmed = query.trim();
        if (trimmed.length() > 80) {
            trimmed = trimmed.substring(0, 80);
        }
        return trimmed;
    }

    @Transactional
    public SiteSettingsResponse updateSettings(SiteSettingsRequest request) {
        SiteSettings settings = currentSettings();
        settings.setSiteName(request.siteName().trim());
        settings.setTagline(trimToNull(request.tagline()));
        settings.setHeroTitle(request.heroTitle().trim());
        settings.setHeroSubtitle(trimToNull(request.heroSubtitle()));
        settings.setLogoUrl(trimToNull(request.logoUrl()));
        settings.setPrimaryColor(trimToNull(request.primaryColor()));
        settings.setAccentColor(trimToNull(request.accentColor()));
        settings.setHeroBackground(trimToNull(request.heroBackground()));
        settings.setFooterText(trimToNull(request.footerText()));
        settings.setSupportEmail(request.supportEmail().trim().toLowerCase(Locale.ROOT));
        settings.setMailFromEmail(request.mailFromEmail() == null || request.mailFromEmail().isBlank()
                ? settings.getSupportEmail()
                : request.mailFromEmail().trim().toLowerCase(Locale.ROOT));
        settings.setMailFromName(trimToNull(request.mailFromName()) == null
                ? settings.getSiteName()
                : request.mailFromName().trim());
        settings.setSupportPhone(trimToNull(request.supportPhone()));
        settings.setEnquiryEnabled(request.enquiryEnabled());
        settings.setEnquiryIntro(trimToNull(request.enquiryIntro()));
        settings.setEnquirySuccessMessage(trimToNull(request.enquirySuccessMessage()));
        return toSettingsResponse(settings);
    }

    @Transactional
    public EnquiryAdminResponse updateEnquiryStatus(UUID id, EnquiryStatusRequest request) {
        Enquiry enquiry = enquiryRepository.findByUuid(id).orElseThrow(() -> ApiException.notFound("Enquiry not found"));
        String status = normalizeEnum(request.status(), ENQUIRY_STATUSES, null);
        if (status == null) {
            throw ApiException.badRequest("Invalid enquiry status");
        }
        enquiry.setStatus(status);
        return toEnquiryAdmin(enquiry);
    }

    @Transactional
    public EnquiryAdminResponse replyToEnquiry(UUID id, EnquiryReplyRequest request) {
        Enquiry enquiry = enquiryRepository.findByUuid(id).orElseThrow(() -> ApiException.notFound("Enquiry not found"));
        String replyBody = request.replyBody() == null ? "" : request.replyBody().trim();
        if (!StringUtils.hasText(replyBody)) {
            throw ApiException.badRequest("Enter a reply message");
        }
        if (!StringUtils.hasText(enquiry.getEmail())) {
            throw ApiException.badRequest("Enquiry has no visitor email");
        }

        MailIdentity identity = mailIdentityService.current();
        String support = StringUtils.hasText(identity.supportEmail())
                ? identity.supportEmail()
                : currentSettings().getSupportEmail();

        Map<String, String> vars = enquiryMailVars(enquiry);
        vars.put("replyBody", replyBody);
        vars.put("supportEmail", blank(support));
        if (!StringUtils.hasText(vars.get("subject"))) {
            vars.put("subject", "your enquiry");
        }

        boolean sent = templatedEmailService.send("enquiry-reply", enquiry.getEmail().trim(), support, vars);
        if (!sent) {
            throw ApiException.unavailable("Could not send the reply email. Check mail settings and try again.");
        }

        enquiry.setReplyBody(replyBody);
        enquiry.setRepliedAt(Instant.now());
        enquiry.setRepliedByUserId(SecurityUtils.currentUserId());
        enquiry.setStatus("REPLIED");
        log.info("Enquiry reply sent to {} by user {}", enquiry.getEmail(), SecurityUtils.currentUserId());
        return toEnquiryAdmin(enquiry);
    }

    private SiteSettings currentSettings() {
        return settingsRepository.findBySiteKey(DEFAULT_KEY).orElseGet(() -> settingsRepository.save(SiteSettings.builder()
                .siteKey(DEFAULT_KEY)
                .siteName("Catalog Studio")
                .tagline("Seller tools for listings, labels, and growth")
                .heroTitle("Crop labels, estimate profit, and fill listings faster")
                .heroSubtitle("Catalog Studio crops Flipkart and Meesho shipping labels in your browser, estimates Meesho margins, and pairs a Chrome extension that fills GST and HSN. You always submit the listing yourself.")
                .logoUrl("/logo.svg")
                .primaryColor("#0f766e")
                .accentColor("#38bdf8")
                .heroBackground("#07111f")
                .footerText("Catalog Studio seller tools.")
                .supportEmail("support@catalogstudio.in")
                .mailFromEmail("support@catalogstudio.in")
                .mailFromName("Catalog Studio")
                .supportPhone("+91 98765 43210")
                .enquiryEnabled(true)
                .enquiryIntro("Send a question about crop, calculator, or the extension.")
                .enquirySuccessMessage("Thanks. We received your enquiry.")
                .build()));
    }

    private void queueEnquiryEmails(String fallbackInbox, String visitorEmail, Map<String, String> vars) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchEnquiryEmails(fallbackInbox, visitorEmail, vars);
                }
            });
            return;
        }
        dispatchEnquiryEmails(fallbackInbox, visitorEmail, vars);
    }

    private Map<String, String> enquiryMailVars(Enquiry enquiry) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", enquiry.getName());
        vars.put("email", enquiry.getEmail());
        vars.put("phone", blank(enquiry.getPhone()));
        vars.put("storeName", blank(enquiry.getStoreName()));
        vars.put("subject", blank(enquiry.getSubject()));
        vars.put("message", enquiry.getMessage());
        return vars;
    }

    private void dispatchEnquiryEmails(String fallbackInbox, String visitorEmail, Map<String, String> vars) {
        try {
            MailIdentity identity = mailIdentityService.current();
            String support = StringUtils.hasText(identity.supportEmail()) ? identity.supportEmail() : fallbackInbox;
            if (!StringUtils.hasText(support)) {
                log.error("Enquiry stored but no support inbox is configured");
                return;
            }
            boolean notified = templatedEmailService.send("enquiry-received", support, visitorEmail, vars);
            if (!notified) {
                log.error("Enquiry support email was not delivered to {}", support);
            } else {
                log.info("Enquiry support email sent to {}", support);
            }
            if (StringUtils.hasText(visitorEmail) && !visitorEmail.equalsIgnoreCase(support)) {
                boolean acknowledged = templatedEmailService.send("enquiry-ack", visitorEmail, support, vars);
                if (!acknowledged) {
                    log.error("Enquiry acknowledgement was not delivered to {}", visitorEmail);
                } else {
                    log.info("Enquiry acknowledgement sent to {}", visitorEmail);
                }
            }
        } catch (Exception ex) {
            log.error("Could not email enquiry: {}", ex.getMessage());
        }
    }

    private Branding toBranding(SiteSettings settings) {
        return new Branding(
                settings.getSiteName(),
                settings.getTagline(),
                settings.getHeroTitle(),
                settings.getHeroSubtitle(),
                settings.getLogoUrl(),
                settings.getPrimaryColor(),
                settings.getAccentColor(),
                settings.getHeroBackground(),
                settings.getFooterText()
        );
    }

    private SiteSettingsResponse toSettingsResponse(SiteSettings settings) {
        return new SiteSettingsResponse(
                settings.getSiteName(),
                settings.getTagline(),
                settings.getHeroTitle(),
                settings.getHeroSubtitle(),
                settings.getLogoUrl(),
                settings.getPrimaryColor(),
                settings.getAccentColor(),
                settings.getHeroBackground(),
                settings.getFooterText(),
                settings.getSupportEmail(),
                settings.getMailFromEmail(),
                settings.getMailFromName(),
                settings.getSupportPhone(),
                settings.isEnquiryEnabled(),
                settings.getEnquiryIntro(),
                settings.getEnquirySuccessMessage()
        );
    }

    private EnquiryAdminResponse toEnquiryAdmin(Enquiry enquiry) {
        return new EnquiryAdminResponse(
                enquiry.getUuid(),
                enquiry.getName(),
                enquiry.getEmail(),
                enquiry.getPhone(),
                enquiry.getStoreName(),
                enquiry.getSubject(),
                enquiry.getMessage(),
                enquiry.getStatus(),
                enquiry.getReplyBody(),
                enquiry.getRepliedAt(),
                enquiry.getCreatedAt()
        );
    }

    private static String normalizeEnum(String value, Set<String> allowed, String fallback) {
        if (!StringUtils.hasText(value)) {
            return fallback;
        }
        String upper = value.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(upper) ? upper : fallback;
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private static String blank(String value) {
        return StringUtils.hasText(value) ? value : "-";
    }
}
