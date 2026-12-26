package com.catalogstudio.email.campaigns;

import com.catalogstudio.campaign.service.CampaignBillingErrors;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.entity.CampaignContentPage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ZohoCampaignsSendService {

    public static final String NOT_CONFIGURED =
            "Zoho Campaigns is not configured. Add the Campaigns OAuth keys and topic id before sending campaign email.";

    /** Stay under Zoho listsubscribe limit of 500 calls per minute. */
    private static final long SUBSCRIBE_GAP_MS = 150L;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final ZohoCampaignsProperties properties;
    private final ZohoCampaignsClient client;
    private final CampaignContentPageRepository contentPages;
    private final CatalogStudioProperties catalogStudioProperties;
    private volatile boolean customFieldsReady;
    private long lastSubscribeAt;

    public boolean configured() {
        return properties.configured();
    }

    public String capabilityMessage() {
        if (configured()) {
            return "Zoho Campaigns is ready for bulk and promotional email.";
        }
        return NOT_CONFIGURED;
    }

    /**
     * @return {@code null} on success, otherwise a provider error
     */
    public String sendOne(String to, String name, String subject, String html) {
        if (!StringUtils.hasText(to)) {
            return "User has no email";
        }
        return sendBulk(
                "CS test " + Instant.now().toEpochMilli(),
                subject,
                html,
                List.of(new ZohoCampaignsRecipient(to, name, ZohoCampaignsTemplate.contactFields(to, name, null))));
    }

    public String sendBulk(String campaignName, String subject, String html, List<ZohoCampaignsRecipient> recipients) {
        return sendBulkResult(campaignName, subject, html, recipients).error();
    }

    public ZohoCampaignsSendResult sendBulkResult(
            String campaignName,
            String subject,
            String html,
            List<ZohoCampaignsRecipient> recipients
    ) {
        if (!configured()) {
            return ZohoCampaignsSendResult.failed(NOT_CONFIGURED);
        }
        List<ZohoCampaignsRecipient> clean = uniqueRecipients(recipients);
        if (clean.isEmpty()) {
            return ZohoCampaignsSendResult.failed("No campaign email recipients");
        }
        if (!StringUtils.hasText(html)) {
            return ZohoCampaignsSendResult.failed("Campaign email content is empty");
        }
        String origin = publicOrigin();
        if (!origin.startsWith("https://")) {
            return ZohoCampaignsSendResult.failed(
                    "Zoho Campaigns needs a public HTTPS app origin so it can import the campaign HTML.");
        }
        try {
            ensureFields();
            Set<String> rejectedEmails = new HashSet<>();
            String listKey = createList(campaignName, clean, rejectedEmails);
            int subscribed = 0;
            for (ZohoCampaignsRecipient recipient : clean) {
                if (rejectedEmails.contains(recipient.email())) {
                    continue;
                }
                paceSubscribe();
                try {
                    client.subscribe(listKey, recipient.fields(), properties.topicId());
                    subscribed++;
                } catch (RuntimeException ex) {
                    if (isContactLevelError(ex.getMessage())) {
                        rejectedEmails.add(recipient.email());
                        log.warn("Skipping Zoho Campaigns contact {}: {}", recipient.email(), ex.getMessage());
                    } else {
                        throw ex;
                    }
                }
            }
            if (subscribed == 0) {
                return ZohoCampaignsSendResult.failed(
                        "No valid contacts were accepted by Zoho Campaigns (skipped " + rejectedEmails.size() + ")");
            }
            String contentUrl = publishHtml(html);
            String campaignKey = client.createCampaign(
                    uniqueName(campaignName),
                    StringUtils.hasText(subject) ? subject : "Catalog Studio",
                    contentUrl,
                    listKey,
                    properties.resolvedFromEmail(),
                    properties.resolvedFromName(),
                    properties.topicId());
            client.sendCampaign(campaignKey);
            log.info("Zoho Campaigns accepted {} recipients (skipped {} invalid) list={} campaign={}",
                    subscribed, rejectedEmails.size(), listKey, campaignKey);
            return ZohoCampaignsSendResult.success(listKey, campaignKey);
        } catch (RuntimeException ex) {
            log.warn("Zoho Campaigns send failed: {}", ex.getMessage());
            return ZohoCampaignsSendResult.failed(
                    ex.getMessage() == null ? "Zoho Campaigns send failed" : ex.getMessage());
        }
    }

    @Transactional
    public String publishHtml(String html) {
        CampaignContentPage page = contentPages.save(CampaignContentPage.builder()
                .html(wrapHtml(html))
                .expiresAt(Instant.now().plusSeconds(24 * 3600))
                .build());
        return publicOrigin() + "/api/v1/campaign-content/" + page.getToken();
    }

    @Transactional(readOnly = true)
    public String readHtml(UUID token) {
        return contentPages.findByToken(token)
                .filter(page -> page.getExpiresAt() == null || page.getExpiresAt().isAfter(Instant.now()))
                .map(CampaignContentPage::getHtml)
                .orElse(null);
    }

    @Transactional
    public void purgeExpired() {
        contentPages.deleteByExpiresAtBefore(Instant.now());
    }

    private String publicOrigin() {
        String origin = catalogStudioProperties.cors() == null
                ? "https://www.catalogstudio.in"
                : catalogStudioProperties.cors().publicAppOrigin();
        return origin.replaceAll("/+$", "");
    }

    private synchronized void paceSubscribe() {
        long wait = SUBSCRIBE_GAP_MS - (System.currentTimeMillis() - lastSubscribeAt);
        if (lastSubscribeAt > 0 && wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Zoho Campaigns contact sync was interrupted");
            }
        }
        lastSubscribeAt = System.currentTimeMillis();
    }

    private void ensureFields() {
        if (customFieldsReady) {
            return;
        }
        client.ensureCustomField("CSPLAN");
        client.ensureCustomField("CSENDDATE");
        client.ensureCustomField("CSDAYSLEFT");
        client.ensureMergeTag("CSPLAN", "");
        client.ensureMergeTag("CSENDDATE", "");
        client.ensureMergeTag("CSDAYSLEFT", "0");
        customFieldsReady = true;
    }

    private String createList(
            String campaignName,
            List<ZohoCampaignsRecipient> recipients,
            Set<String> rejectedEmails
    ) {
        List<String> emails = recipients.stream().map(ZohoCampaignsRecipient::email).toList();
        String listName = uniqueName(campaignName);
        int first = Math.min(10, emails.size());
        String listKey = null;
        int nextIndex = first;
        try {
            listKey = client.createPrivateList(listName, String.join(",", emails.subList(0, first)));
        } catch (RuntimeException ex) {
            if (!isContactLevelError(ex.getMessage())) {
                throw ex;
            }
            // One bad email in the first chunk rejected the whole batch — find the first valid email.
            for (int i = 0; i < emails.size(); i++) {
                String candidate = emails.get(i);
                try {
                    listKey = client.createPrivateList(uniqueName(campaignName), candidate);
                    nextIndex = i + 1;
                    break;
                } catch (RuntimeException singleEx) {
                    if (isContactLevelError(singleEx.getMessage())) {
                        rejectedEmails.add(candidate);
                        log.warn("Skipping invalid Zoho Campaigns contact {} during list creation: {}",
                                candidate, singleEx.getMessage());
                    } else {
                        throw singleEx;
                    }
                }
            }
            if (!StringUtils.hasText(listKey)) {
                throw new IllegalStateException("No valid email addresses accepted by Zoho Campaigns");
            }
        }
        for (int i = nextIndex; i < emails.size(); i += 10) {
            int end = Math.min(i + 10, emails.size());
            List<String> chunk = emails.subList(i, end);
            try {
                client.addEmails(listKey, String.join(",", chunk));
            } catch (RuntimeException ex) {
                if (!isContactLevelError(ex.getMessage())) {
                    throw ex;
                }
                for (String single : chunk) {
                    try {
                        client.addEmails(listKey, single);
                    } catch (RuntimeException singleEx) {
                        if (isContactLevelError(singleEx.getMessage())) {
                            rejectedEmails.add(single);
                            log.warn("Skipping invalid Zoho Campaigns contact {} during bulk add: {}",
                                    single, singleEx.getMessage());
                        } else {
                            throw singleEx;
                        }
                    }
                }
            }
        }
        return listKey;
    }

    private static boolean isContactLevelError(String message) {
        if (!StringUtils.hasText(message) || CampaignBillingErrors.isBillingOrQuotaError(message)) {
            return false;
        }
        String m = message.toLowerCase(Locale.ROOT);
        if (m.contains("oauth") || m.contains("token") || m.contains("unauthorized") || m.contains("forbidden")) {
            return false;
        }
        return m.contains("2007")
                || m.contains("invalid contact")
                || m.contains("invalid email")
                || m.contains("invalid contact email")
                || m.contains("role-based")
                || m.contains("group email")
                || m.contains("unsubscribed")
                || m.contains("bounced")
                || m.contains("do-not-mail")
                || m.contains("donotmail")
                || m.contains("blocklist")
                || m.contains("blacklist")
                || m.contains("suppressed")
                || m.contains("already exists");
    }

    private static boolean isValidEmail(String email) {
        if (!StringUtils.hasText(email) || email.length() > 254 || email.contains("..")) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email).matches();
    }

    private static List<ZohoCampaignsRecipient> uniqueRecipients(List<ZohoCampaignsRecipient> recipients) {
        List<ZohoCampaignsRecipient> clean = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (recipients == null) {
            return clean;
        }
        for (ZohoCampaignsRecipient recipient : recipients) {
            if (recipient == null || !StringUtils.hasText(recipient.email())) {
                continue;
            }
            String email = recipient.email().trim().toLowerCase(Locale.ROOT);
            if (!isValidEmail(email) || !seen.add(email)) {
                continue;
            }
            clean.add(new ZohoCampaignsRecipient(
                    email,
                    recipient.name(),
                    recipient.fields() == null
                            ? ZohoCampaignsTemplate.contactFields(email, recipient.name(), null)
                            : recipient.fields()));
        }
        return clean;
    }

    private static String uniqueName(String campaignName) {
        String base = StringUtils.hasText(campaignName) ? campaignName.trim() : "Catalog Studio campaign";
        if (base.length() > 60) {
            base = base.substring(0, 60);
        }
        return base + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String wrapHtml(String html) {
        String body = html == null ? "" : html;
        String footer = "<p style=\"margin-top:24px;font-size:12px;color:#64748b\">"
                + "<a href=\"$[LI:UNSUBSCRIBE]$\">Unsubscribe</a></p>";
        boolean hasUnsub = body.contains("$[LI:UNSUBSCRIBE]$")
                || body.toLowerCase(Locale.ROOT).contains("unsubscribe");
        if (body.toLowerCase(Locale.ROOT).contains("<html")) {
            if (hasUnsub) {
                return body;
            }
            int close = body.toLowerCase(Locale.ROOT).lastIndexOf("</body>");
            if (close >= 0) {
                return body.substring(0, close) + footer + body.substring(close);
            }
            return body + footer;
        }
        if (!hasUnsub) {
            body = body + footer;
        }
        return "<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"robots\" content=\"noindex\"></head><body>"
                + body + "</body></html>";
    }
}
