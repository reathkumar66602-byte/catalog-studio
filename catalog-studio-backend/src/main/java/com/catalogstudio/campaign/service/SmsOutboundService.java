package com.catalogstudio.campaign.service;

import com.catalogstudio.config.CatalogStudioProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsOutboundService {

    private final CatalogStudioProperties properties;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public boolean configured() {
        CatalogStudioProperties.Sms sms = properties.sms();
        return sms != null
                && sms.sendEnabled()
                && StringUtils.hasText(sms.apiUrl())
                && StringUtils.hasText(sms.apiToken())
                && StringUtils.hasText(sms.senderKey())
                && (StringUtils.hasText(sms.templateAlias()) || StringUtils.hasText(sms.templateKey()));
    }

    public String capabilityMessage() {
        if (configured()) {
            String provider = providerKey(properties.sms());
            return "msg91".equals(provider)
                    ? "SMS delivery is on (MSG91 Flow + DLT sender/template)."
                    : "SMS delivery is on (Zoho CPaaS + DLT sender/template).";
        }
        CatalogStudioProperties.Sms sms = properties.sms();
        String provider = sms == null ? "msg91" : providerKey(sms);
        if (sms == null || !sms.sendEnabled()) {
            return "msg91".equals(provider)
                    ? "SMS send is disabled. Register a 6-char DLT header + MSG91 Flow template, then set "
                            + "CATALOGSTUDIO_SMS_SEND_ENABLED=true with PROVIDER=msg91."
                    : "SMS send is disabled. Set CATALOGSTUDIO_SMS_SEND_ENABLED=true after DLT sender + template "
                            + "are approved in Zoho.";
        }
        if (!StringUtils.hasText(sms.apiToken())) {
            return "msg91".equals(provider)
                    ? "SMS API token missing (MSG91 authkey)."
                    : "SMS API token missing (Zoho agent API key).";
        }
        if (!StringUtils.hasText(sms.senderKey())) {
            return "SMS sender_key missing — TRAI/DLT Sender ID (6 characters for India).";
        }
        if (!StringUtils.hasText(sms.templateAlias()) && !StringUtils.hasText(sms.templateKey())) {
            return "msg91".equals(provider)
                    ? "SMS template_id missing — create a Flow/template in MSG91 and map the DLT content."
                    : "SMS template alias/key missing — create and approve a template in Zoho CPaaS.";
        }
        return "SMS is not fully configured.";
    }

    /**
     * Sends one SMS. Returns null on success, otherwise a skip/error reason.
     */
    public String sendText(String mobile, String body) {
        return sendPromo(mobile, body, null, null);
    }

    /**
     * Promo SMS for India DLT campaign shapes:
     * content-only, link-only, phone-only, content+link, content+phone, link+phone, or all three.
     * Content uses consecutive DLT {@code {#alphanumeric#}} tags (up to 120 chars content-only,
     * 80 when URL and/or phone tags are also present).
     */
    public String sendPromo(String mobile, String content, String link, String supplierPhone) {
        if (!configured()) {
            return capabilityMessage();
        }
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        CatalogStudioProperties.Sms sms = properties.sms();
        String provider = providerKey(sms);
        try {
            SmsPayload payload = buildPromoPayload(sms, content, link, supplierPhone);
            return switch (provider) {
                case "msg91" -> sendMsg91(sms, digits, payload.body(), payload.templateId());
                case "zoho" -> sendZoho(sms, digits, payload.body());
                default -> "Unsupported SMS provider: " + provider;
            };
        } catch (Exception ex) {
            log.warn("SMS send failed to {}: {}", mobile, ex.toString());
            return "SMS send failed";
        }
    }

    private record SmsPayload(String body, String templateId) {}

    private static SmsPayload buildPromoPayload(
            CatalogStudioProperties.Sms sms, String content, String link, String supplierPhone) {
        String text = content == null ? "" : content.replace('\n', ' ').trim();
        String phone = normalizeIndiaMobile(supplierPhone);
        if (!StringUtils.hasText(phone)) {
            phone = extractIndiaMobile(text);
            if (StringUtils.hasText(phone)) {
                text = stripPhone(text, phone).trim();
            }
        }
        String url = StringUtils.hasText(link) ? link.trim() : extractHttpUrl(text);
        if (StringUtils.hasText(url) && !StringUtils.hasText(link)) {
            text = stripUrl(text, url).trim();
        }
        boolean hasUrl = StringUtils.hasText(url);
        boolean hasPhone = StringUtils.hasText(phone);
        if (!StringUtils.hasText(text)) {
            if (hasUrl && hasPhone) {
                text = "Catalog Studio offer";
            } else if (hasUrl) {
                text = "View Catalog Studio offer details here";
            } else if (hasPhone) {
                text = "Contact Catalog Studio seller for this offer";
            } else {
                text = "Catalog Studio campaign update";
            }
        }

        String fallback = StringUtils.hasText(sms.templateKey())
                ? sms.templateKey().trim()
                : (sms.templateAlias() == null ? "" : sms.templateAlias().trim());

        // DLT shapes (TrueConnect header CTLGST) — consecutive {#alphanumeric#} so multi-word
        // campaign text is valid (spaced tags only allow one word each):
        // CONTENT: ... {#alphanumeric#}{#alphanumeric#}{#alphanumeric#}   (~120 chars)
        // LINK:    ... {#alphanumeric#}{#alphanumeric#} {#url#}           (~80 + URL)
        // PHONE:   ... {#alphanumeric#}{#alphanumeric#} Call {#number#}   (~80 + phone)
        // BOTH:    ... {#alphanumeric#}{#alphanumeric#} {#url#} Call {#number#}
        if (hasUrl && hasPhone) {
            String te = firstNonBlank(sms.templateKeyBoth(), firstNonBlank(sms.templateKeyLink(), fallback));
            return new SmsPayload(truncateAlphanumeric(text, 80) + " " + url + " Call " + phone, te);
        }
        if (hasUrl) {
            String te = firstNonBlank(sms.templateKeyLink(), fallback);
            return new SmsPayload(truncateAlphanumeric(text, 80) + " " + url, te);
        }
        if (hasPhone) {
            String te = firstNonBlank(sms.templateKeyPhone(), fallback);
            return new SmsPayload(truncateAlphanumeric(text, 80) + " Call " + phone, te);
        }
        String te = firstNonBlank(sms.templateKeyContent(), fallback);
        return new SmsPayload(truncateAlphanumeric(text, 120), te);
    }

    private String sendMsg91(CatalogStudioProperties.Sms sms, String digits, String body, String templateId)
            throws Exception {
        String mobiles = digits.length() == 10 ? ("91" + digits) : digits;
        String te = StringUtils.hasText(templateId) ? templateId.trim() : "";
        if (!StringUtils.hasText(te)) {
            te = StringUtils.hasText(sms.templateKey())
                    ? sms.templateKey().trim()
                    : sms.templateAlias().trim();
        }
        if (useMsg91DltV2(sms, te)) {
            return sendMsg91DltV2(sms, mobiles, te, body);
        }
        return sendMsg91Flow(sms, mobiles, te, body);
    }

    /** Numeric TRAI/DLT Content Template IDs are sent via MSG91 v2 with PE_ID + DLT_TE_ID. */
    private static boolean useMsg91DltV2(CatalogStudioProperties.Sms sms, String templateId) {
        return StringUtils.hasText(sms.peId())
                && StringUtils.hasText(templateId)
                && templateId.chars().allMatch(Character::isDigit)
                && templateId.length() >= 15;
    }

    private String sendMsg91DltV2(
            CatalogStudioProperties.Sms sms, String mobiles, String dltTemplateId, String body)
            throws Exception {
        String prefix = sms.contentPrefix() == null ? "" : sms.contentPrefix();
        // docker/.env often strips a trailing space after ":" — keep DLT exact spacing
        if (!prefix.isEmpty() && prefix.endsWith(":") && !prefix.endsWith(": ")) {
            prefix = prefix + " ";
        }
        String message = prefix + (body == null ? "" : body);
        StringBuilder url = new StringBuilder(420);
        url.append("https://api.msg91.com/api/v2/sendsms")
                .append("?authkey=").append(urlEncode(sms.apiToken().trim()))
                .append("&mobiles=").append(urlEncode(mobiles))
                .append("&message=").append(urlEncode(message))
                .append("&sender=").append(urlEncode(sms.senderKey().trim()))
                .append("&route=4")
                .append("&DLT_TE_ID=").append(urlEncode(dltTemplateId))
                .append("&PE_ID=").append(urlEncode(sms.peId().trim()))
                .append("&response=json");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .GET()
                .build();
        return interpretMsg91Response(httpClient.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    private String sendMsg91Flow(
            CatalogStudioProperties.Sms sms, String mobiles, String templateId, String body)
            throws Exception {
        String mergeField = StringUtils.hasText(sms.mergeBodyField()) ? sms.mergeBodyField().trim() : "body";

        StringBuilder json = new StringBuilder(320);
        json.append("{\"template_id\":").append(toJsonString(templateId))
                .append(",\"sender\":").append(toJsonString(sms.senderKey().trim()))
                .append(",\"short_url\":\"0\"")
                .append(",\"recipients\":[{")
                .append("\"mobiles\":").append(toJsonString(mobiles))
                .append(',').append(toJsonString(mergeField)).append(':')
                .append(toJsonString(body == null ? "" : body))
                .append("}]}");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(sms.apiUrl().trim()))
                .timeout(Duration.ofSeconds(30))
                .header("authkey", sms.apiToken().trim())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.toString().getBytes(StandardCharsets.UTF_8)))
                .build();
        return interpretMsg91Response(httpClient.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    private String interpretMsg91Response(HttpResponse<String> response) {
        String responseBody = response.body() == null ? "" : response.body();
        if (response.statusCode() >= 400) {
            String detail = truncate(responseBody);
            log.warn("MSG91 SMS HTTP {}: {}", response.statusCode(), detail);
            return "SMS provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        // MSG91 often returns HTTP 200 with {"type":"error",...}
        String lower = responseBody.toLowerCase();
        if (lower.contains("\"type\":\"error\"") || lower.contains("\"code\":\"201\"")) {
            String detail = truncate(responseBody);
            log.warn("MSG91 SMS error body: {}", detail);
            return "SMS provider error: " + detail;
        }
        return null;
    }

    private static String urlEncode(String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private String sendZoho(CatalogStudioProperties.Sms sms, String digits, String body) throws Exception {
        String to = digits.startsWith("+") ? digits : ("+" + digits);
        if (!to.startsWith("+91") && digits.length() == 10) {
            to = "+91" + digits;
        }
        StringBuilder json = new StringBuilder(320);
        json.append("{\"sender_key\":").append(toJsonString(sms.senderKey().trim()))
                .append(",\"to\":[{\"mobile_no\":").append(toJsonString(to)).append("}]");
        if (StringUtils.hasText(sms.templateKey())) {
            json.append(",\"template_key\":").append(toJsonString(sms.templateKey().trim()));
        } else {
            json.append(",\"template_alias\":").append(toJsonString(sms.templateAlias().trim()));
        }
        String mergeField = StringUtils.hasText(sms.mergeBodyField()) ? sms.mergeBodyField().trim() : "body";
        json.append(",\"merge_info\":{")
                .append(toJsonString(mergeField)).append(':').append(toJsonString(body == null ? "" : body))
                .append("}}");

        String auth = sms.apiToken().trim();
        if (!auth.regionMatches(true, 0, "Zoho-enczapikey", 0, "Zoho-enczapikey".length())) {
            auth = "Zoho-enczapikey " + auth;
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(sms.apiUrl().trim()))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", auth)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.toString().getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            String detail = truncate(response.body());
            log.warn("Zoho SMS HTTP {}: {}", response.statusCode(), detail);
            return "SMS provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        return null;
    }

    private static String providerKey(CatalogStudioProperties.Sms sms) {
        return sms.provider() == null ? "msg91" : sms.provider().trim().toLowerCase();
    }

    private static String truncate(String body) {
        if (body == null) {
            return "";
        }
        return body.length() <= 300 ? body : body.substring(0, 300);
    }

    private static String digitsOnly(String mobile) {
        if (mobile == null) {
            return "";
        }
        return mobile.replaceAll("[^0-9]", "");
    }

    private static String firstNonBlank(String primary, String fallback) {
        return StringUtils.hasText(primary) ? primary.trim() : fallback;
    }

    private static String truncateAlphanumeric(String value, int max) {
        if (value == null) {
            return "";
        }
        String t = value.trim();
        return t.length() <= max ? t : t.substring(0, max).trim();
    }

    private static String normalizeIndiaMobile(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String d = digitsOnly(raw);
        if (d.length() == 12 && d.startsWith("91")) {
            d = d.substring(2);
        } else if (d.length() == 11 && d.startsWith("0")) {
            d = d.substring(1);
        }
        if (d.length() == 10 && d.charAt(0) >= '6' && d.charAt(0) <= '9') {
            return d;
        }
        return "";
    }

    private static String extractIndiaMobile(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:\\+?91[\\s-]*)?([6-9]\\d{9})")
                .matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String extractHttpUrl(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(https?://\\S+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(text);
        return m.find() ? m.group(1).replaceAll("[.,;:!?)\\]]+$", "") : "";
    }

    private static String stripPhone(String text, String phone) {
        if (!StringUtils.hasText(text) || !StringUtils.hasText(phone)) {
            return text == null ? "" : text;
        }
        return text
                .replaceAll("(?i)(?:\\+?91[\\s-]*)?" + java.util.regex.Pattern.quote(phone), " ")
                .replaceAll("\\s{2,}", " ");
    }

    private static String stripUrl(String text, String url) {
        if (!StringUtils.hasText(text) || !StringUtils.hasText(url)) {
            return text == null ? "" : text;
        }
        return text.replace(url, " ").replaceAll("\\s{2,}", " ");
    }

    private static String toJsonString(String value) {
        String escaped = value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
        return "\"" + escaped + "\"";
    }
}
