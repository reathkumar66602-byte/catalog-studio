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

    /** True when SMS provider is on and an OTP DLT template id is configured. */
    public boolean otpConfigured() {
        CatalogStudioProperties.Sms sms = properties.sms();
        return configured() && sms != null && StringUtils.hasText(sms.templateKeyOtp());
    }

    public String otpCapabilityMessage() {
        if (otpConfigured()) {
            return "SMS OTP is ready.";
        }
        if (!configured()) {
            return capabilityMessage();
        }
        return "SMS OTP template pending approval. Register a transactional DLT template matching "
                + "otp-body-template, then set CATALOGSTUDIO_SMS_TEMPLATE_KEY_OTP — sends work automatically.";
    }

    /**
     * Transactional OTP SMS. Returns null on success.
     * Body/TE id come from env so approval does not need a code change.
     */
    public String sendOtp(String mobile, String code, int expiresMinutes) {
        if (!otpConfigured()) {
            return otpCapabilityMessage();
        }
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        CatalogStudioProperties.Sms sms = properties.sms();
        String tmpl = StringUtils.hasText(sms.otpBodyTemplate())
                ? sms.otpBodyTemplate().trim()
                : "Your Catalog Studio verification code is {otp}. Valid for {minutes} minutes. Do not share with anyone.";
        String body = tmpl
                .replace("{otp}", code == null ? "" : code)
                .replace("{minutes}", String.valueOf(Math.max(1, expiresMinutes)));
        String te = sms.templateKeyOtp().trim();
        try {
            // CS_AUTH_OTP on TrueConnect is registered WITH content-prefix
            // ("SHRITAJI - Catalog Studio: Your Catalog Studio verification code...").
            // Promo and OTP both need the prefix for DLT scrubbing to pass.
            return switch (providerKey(sms)) {
                case "msg91" -> sendMsg91(sms, digits, body, te, true);
                case "zoho" -> sendZoho(sms, digits, body);
                default -> "Unsupported SMS provider: " + providerKey(sms);
            };
        } catch (Exception ex) {
            log.warn("SMS OTP send failed to {}: {}", mobile, ex.toString());
            return "SMS OTP send failed";
        }
    }

    public static final int SMS_PRODUCT_MAX = 30;
    /** @deprecated use {@link #SMS_PRODUCT_MAX} */
    public static final int SMS_GREETING_MAX = SMS_PRODUCT_MAX;
    public static final String SMS_SHAPE_CONTENT = "CONTENT";
    public static final String SMS_SHAPE_LINK = "LINK";
    public static final String SMS_WHITELIST_URL = "https://catalogstudio.in";
    /** Fills the Hello {#var#} slot when seller only sets product name. */
    public static final String DEFAULT_GREETING = "Partner";
    public static final String DEFAULT_CONTENT_BODY =
            "Hello {greeting}, new wholesale {product} deals are live today. Check your catalogue for rates. Reply STOP to opt out.";
    public static final String DEFAULT_LINK_BODY =
            "Hello {greeting}, new wholesale {product} deals are live today. View the catalogue at {url} Reply STOP to opt out.";

    /**
     * Promo SMS for India DLT (header CTLGST). Live shapes today:
     * <ul>
     *   <li>CONTENT — Hello {greeting} + wholesale {product} (no URL)</li>
     *   <li>LINK — Hello {greeting} + wholesale {product} + whitelisted catalogue {url}</li>
     * </ul>
     * Phone / Call-number shapes are intentionally not used: seller callback numbers are not
     * CTA-whitelisted under the PE, and sharing store numbers in SMS is a weak product path.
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
            // supplierPhone ignored for DLT go-live (no approved {#cbn#} phone template).
            SmsPayload payload = buildPromoPayload(sms, content, link, null);
            return switch (provider) {
                case "msg91" -> sendMsg91(sms, digits, payload.body(), payload.templateId(), true);
                case "zoho" -> sendZoho(sms, digits, payload.body());
                default -> "Unsupported SMS provider: " + provider;
            };
        } catch (Exception ex) {
            log.warn("SMS send failed to {}: {}", mobile, ex.toString());
            return "SMS send failed";
        }
    }

    /**
     * Cheap preview/validate for seller UI + submit. Not used on the per-recipient send hot path.
     */
    public SmsPreview preview(String shape, String productName) {
        CatalogStudioProperties.Sms sms = properties.sms();
        String normalizedShape = normalizeShape(shape);
        java.util.List<String> issues = new java.util.ArrayList<>();
        String cleanedProduct = productName == null ? "" : productName.replace('\n', ' ').trim();

        if (!StringUtils.hasText(cleanedProduct)) {
            issues.add("Enter the product name (max " + SMS_PRODUCT_MAX + " characters). Example: saree, shoes, electronics.");
        } else {
            if (cleanedProduct.length() > SMS_PRODUCT_MAX) {
                issues.add("Product name must be " + SMS_PRODUCT_MAX + " characters or less.");
            }
            if (StringUtils.hasText(extractIndiaMobile(cleanedProduct))) {
                issues.add("Do not put phone numbers in SMS. Put them on your landing page.");
            }
            if (StringUtils.hasText(extractHttpUrl(cleanedProduct))) {
                issues.add("Do not put links in the product name. Use Catalogue link SMS for the approved URL.");
            }
            if (!isAlphanumericSlot(cleanedProduct)) {
                issues.add("Product name may only use letters, numbers, and spaces (DLT alphanumeric slot).");
            }
        }

        SmsPayload payload = buildPromoPayload(
                sms,
                cleanedProduct,
                SMS_SHAPE_LINK.equals(normalizedShape) ? SMS_WHITELIST_URL : null,
                normalizedShape);
        boolean compatible = issues.isEmpty();
        String note = compatible
                ? "Compatible with India DLT template (" + normalizedShape + "). Product name replaces the wholesale slot."
                : "Not compatible yet — fix the issues below before submit.";
        return new SmsPreview(
                compatible,
                normalizedShape,
                payload.greetingUsed(),
                payload.body(),
                payload.templateId(),
                SMS_WHITELIST_URL,
                note,
                issues);
    }

    public record SmsPreview(
            boolean compatible,
            String shape,
            String greetingUsed,
            String finalSmsBody,
            String templateId,
            String whitelistUrl,
            String note,
            java.util.List<String> issues
    ) {}

    private record SmsPayload(String body, String templateId, String greetingUsed) {}

    /**
     * Builds a body that matches TrueConnect-approved CONTENT / LINK wording exactly
     * (DLT scrubbing rejects free-form campaign text).
     * TrueConnect register texts (vars):
     * CONTENT — Hello {#var#}, new wholesale {#var#} deals are live today. Check your catalogue for rates. Reply STOP to opt out.
     * LINK — Hello {#var#}, new wholesale {#var#} deals are live today. View the catalogue at {#url#} Reply STOP to opt out.
     */
    private static SmsPayload buildPromoPayload(
            CatalogStudioProperties.Sms sms, String content, String link, String forcedShape) {
        String text = content == null ? "" : content.replace('\n', ' ').trim();
        // Never keep phones in SMS body — strip if seller typed one into the description.
        String phoneInText = extractIndiaMobile(text);
        if (StringUtils.hasText(phoneInText)) {
            text = stripPhone(text, phoneInText).trim();
        }

        String url = StringUtils.hasText(link) ? link.trim() : extractHttpUrl(text);
        if (StringUtils.hasText(url) && !StringUtils.hasText(link)) {
            text = stripUrl(text, url).trim();
        }
        // Only allow CTA-whitelisted Catalog Studio URLs on the LINK template.
        url = whitelistCampaignUrl(url);

        boolean useLink = SMS_SHAPE_LINK.equalsIgnoreCase(forcedShape)
                || (forcedShape == null && StringUtils.hasText(url));
        if (SMS_SHAPE_CONTENT.equalsIgnoreCase(forcedShape)) {
            useLink = false;
            url = null;
        }

        String fallback = sms == null
                ? ""
                : (StringUtils.hasText(sms.templateKey())
                        ? sms.templateKey().trim()
                        : (sms.templateAlias() == null ? "" : sms.templateAlias().trim()));

        String product = truncateAlphanumeric(
                StringUtils.hasText(text) ? text : "product", SMS_PRODUCT_MAX);
        String greeting = DEFAULT_GREETING;

        if (useLink) {
            String finalUrl = StringUtils.hasText(url) ? url : SMS_WHITELIST_URL;
            String te = sms == null ? "" : firstNonBlank(sms.templateKeyLink(), fallback);
            String tmpl = sms == null || !StringUtils.hasText(sms.linkBodyTemplate())
                    ? DEFAULT_LINK_BODY
                    : sms.linkBodyTemplate().trim();
            return new SmsPayload(applyBodyTemplate(tmpl, greeting, product, finalUrl), te, product);
        }

        String te = sms == null ? "" : firstNonBlank(sms.templateKeyContent(), fallback);
        String tmpl = sms == null || !StringUtils.hasText(sms.contentBodyTemplate())
                ? DEFAULT_CONTENT_BODY
                : sms.contentBodyTemplate().trim();
        return new SmsPayload(applyBodyTemplate(tmpl, greeting, product, null), te, product);
    }

    private static String applyBodyTemplate(String template, String greeting, String product, String url) {
        String out = template == null ? "" : template;
        out = out.replace("{greeting}", greeting == null ? "" : greeting);
        out = out.replace("{product}", product == null ? "" : product);
        out = out.replace("{url}", url == null ? "" : url);
        return out;
    }

    public static String normalizeShape(String shape) {
        if (!StringUtils.hasText(shape)) {
            return SMS_SHAPE_CONTENT;
        }
        String value = shape.trim().toUpperCase();
        return SMS_SHAPE_LINK.equals(value) ? SMS_SHAPE_LINK : SMS_SHAPE_CONTENT;
    }

    private static boolean isAlphanumericSlot(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(Character.isLetterOrDigit(c) || Character.isWhitespace(c))) {
                return false;
            }
        }
        return true;
    }

    /**
     * CTA whitelist today is {@code https://catalogstudio.in}. Any other host/path (including
     * file CDN URLs) is rewritten to that registered landing so DLT does not scrub the SMS.
     */
    private static String whitelistCampaignUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return null;
        }
        return SMS_WHITELIST_URL;
    }

    private String sendMsg91(
            CatalogStudioProperties.Sms sms,
            String digits,
            String body,
            String templateId,
            boolean applyContentPrefix
    ) throws Exception {
        String mobiles = digits.length() == 10 ? ("91" + digits) : digits;
        String te = StringUtils.hasText(templateId) ? templateId.trim() : "";
        if (!StringUtils.hasText(te)) {
            te = StringUtils.hasText(sms.templateKey())
                    ? sms.templateKey().trim()
                    : sms.templateAlias().trim();
        }
        if (useMsg91DltV2(sms, te)) {
            return sendMsg91DltV2(sms, mobiles, te, body, applyContentPrefix);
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
            CatalogStudioProperties.Sms sms,
            String mobiles,
            String dltTemplateId,
            String body,
            boolean applyContentPrefix
    ) throws Exception {
        String prefix = "";
        if (applyContentPrefix) {
            prefix = sms.contentPrefix() == null ? "" : sms.contentPrefix();
            // docker/.env often strips a trailing space after ":" — keep DLT exact spacing
            if (!prefix.isEmpty() && prefix.endsWith(":") && !prefix.endsWith(": ")) {
                prefix = prefix + " ";
            }
        }
        String message = prefix + (body == null ? "" : body);
        // Log DLT shape without leaking the OTP digits (replace contiguous 4–8 digit runs).
        String preview = message.replaceAll("\\b\\d{4,8}\\b", "******");
        log.info("MSG91 DLT send to {} te={} pe={} sender={} chars={} preview={}",
                mobiles, dltTemplateId, sms.peId(), sms.senderKey(), message.length(), preview);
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
        log.info("MSG91 SMS accepted: {}", truncate(responseBody));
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
