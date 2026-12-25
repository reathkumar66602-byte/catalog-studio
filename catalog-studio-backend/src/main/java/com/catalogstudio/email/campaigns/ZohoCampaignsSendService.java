package com.catalogstudio.email.campaigns;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.entity.CampaignContentPage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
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
            String listKey = createList(campaignName, clean);
            for (ZohoCampaignsRecipient recipient : clean) {
                paceSubscribe();
                client.subscribe(listKey, recipient.fields(), properties.topicId());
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
            log.info("Zoho Campaigns accepted {} recipients list={} campaign={}",
                    clean.size(), listKey, campaignKey);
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

    private String createList(String campaignName, List<ZohoCampaignsRecipient> recipients) {
        List<String> emails = recipients.stream().map(ZohoCampaignsRecipient::email).toList();
        String listName = uniqueName(campaignName);
        int first = Math.min(10, emails.size());
        String listKey = client.createPrivateList(listName, String.join(",", emails.subList(0, first)));
        for (int i = first; i < emails.size(); i += 10) {
            int end = Math.min(i + 10, emails.size());
            client.addEmails(listKey, String.join(",", emails.subList(i, end)));
        }
        return listKey;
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
            if (!email.contains("@") || !seen.add(email)) {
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
