package com.catalogstudio.email.service;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.ZohoCampaignsSendService;
import com.catalogstudio.email.dto.MailIdentity;
import com.catalogstudio.email.dto.OutboundMail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailDispatchService {

    private final CatalogStudioProperties properties;
    private final MailIdentityService identityService;
    private final ZeptoMailTransport zeptoMailTransport;
    private final ZohoSmtpTransport zohoSmtpTransport;
    private final ZohoCampaignsSendService zohoCampaignsSendService;

    public boolean sendHtml(String to, String subject, String htmlBody, String textBody) {
        MailIdentity identity = identityService.current();
        return send(new OutboundMail(
                identity.fromEmail(),
                identity.fromName(),
                to,
                identity.supportEmail(),
                subject,
                htmlBody,
                textBody,
                "catalog-studio"));
    }

    /**
     * Campaign and promo email goes through Zoho Campaigns. Zoho Mail SMTP stays on OTP
     * and other transactional mail.
     */
    public boolean sendCampaignHtml(String to, String subject, String htmlBody, String textBody) {
        return sendCampaignHtmlOrError(to, subject, htmlBody, textBody) == null;
    }

    /**
     * Campaign send that returns {@code null} on success, otherwise a provider error message
     * (used to detect insufficient credits / quota and pause the run).
     */
    public String sendCampaignHtmlOrError(String to, String subject, String htmlBody, String textBody) {
        if (!properties.mail().enabled()) {
            log.info("Mail disabled; skip campaign send to {}", to);
            return "Email sending is disabled";
        }
        if (zohoCampaignsSendService.configured()) {
            return zohoCampaignsSendService.sendOne(to, null, subject, htmlBody);
        }
        return ZohoCampaignsSendService.NOT_CONFIGURED;
    }

    public boolean sendHtml(String to, String replyTo, String subject, String htmlBody, String textBody, String reference) {
        MailIdentity identity = identityService.current();
        return send(new OutboundMail(
                identity.fromEmail(),
                identity.fromName(),
                to,
                replyTo,
                subject,
                htmlBody,
                textBody,
                reference));
    }

    public boolean sendToSupport(String replyTo, String subject, String htmlBody, String textBody) {
        MailIdentity identity = identityService.current();
        return send(new OutboundMail(
                identity.fromEmail(),
                identity.fromName(),
                identity.supportEmail(),
                replyTo,
                subject,
                htmlBody,
                textBody,
                "enquiry"));
    }

    boolean send(OutboundMail mail) {
        if (!properties.mail().enabled()) {
            log.info("Mail disabled; skip send to {}", mail.to());
            return false;
        }
        boolean smtpReady = properties.mail().smtpReady();
        boolean zeptoReady = StringUtils.hasText(properties.mail().zeptomailSendToken());

        if (properties.mail().smtpProvider()) {
            boolean sent = zohoSmtpTransport.send(mail);
            if (sent) {
                return true;
            }
            // Zoho often returns 550 "Unusual sending activity" / UnblockMe — fall back when Zepto is configured.
            if (zeptoReady) {
                log.warn("SMTP send failed for {}; falling back to ZeptoMail", mail.to());
                return zeptoMailTransport.send(mail);
            }
            return false;
        }
        String provider = properties.mail().provider() == null ? "zoho" : properties.mail().provider().trim();
        if ("zeptomail".equalsIgnoreCase(provider)) {
            if (zeptoReady) {
                boolean sent = zeptoMailTransport.send(mail);
                if (sent) {
                    return true;
                }
                if (smtpReady) {
                    log.warn("ZeptoMail send failed for {}; falling back to SMTP", mail.to());
                    return zohoSmtpTransport.send(mail);
                }
                return false;
            }
            // Misconfiguration: MAIL_PROVIDER=zeptomail but token empty — use SMTP if available instead of failing OTP.
            if (smtpReady) {
                log.error(
                        "MAIL_PROVIDER=zeptomail but ZEPTOMAIL_SEND_TOKEN is empty; sending via SMTP for {}",
                        mail.to());
                return zohoSmtpTransport.send(mail);
            }
            log.error("MAIL_PROVIDER=zeptomail but ZEPTOMAIL_SEND_TOKEN is empty and SMTP is not configured");
            return false;
        }
        log.warn("Unknown MAIL_PROVIDER '{}'; skip send", provider);
        return false;
    }

    public MailIdentity identity() {
        return identityService.current();
    }

    static boolean hasAddress(String value) {
        return StringUtils.hasText(value);
    }
}
