package com.catalogstudio.campaign.service;

import com.catalogstudio.campaign.dto.WhatsAppTemplateSend;
import com.catalogstudio.config.CatalogStudioProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppOutboundService {

    private final CatalogStudioProperties properties;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public boolean configured() {
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        if (wa == null
                || !wa.sendEnabled()
                || !StringUtils.hasText(wa.apiUrl())
                || !StringUtils.hasText(wa.apiToken())) {
            return false;
        }
        String provider = providerKey(wa);
        if ("meta".equals(provider)) {
            // Template name can be supplied per send (DB) or via env alias.
            return StringUtils.hasText(wa.fromNumber());
        }
        if ("zoho".equals(provider)) {
            return StringUtils.hasText(wa.fromNumber())
                    && (StringUtils.hasText(wa.templateAlias()) || StringUtils.hasText(wa.templateKey()));
        }
        return true;
    }

    public String capabilityMessage() {
        if (configured()) {
            return "WhatsApp delivery is on.";
        }
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        String provider = wa == null ? "meta" : providerKey(wa);
        if (wa == null || !wa.sendEnabled()) {
            if ("meta".equals(provider)) {
                return "WhatsApp send is disabled. Create a Meta Cloud API system-user token + phone number id "
                        + "for WABA 1768199410953003, approve a marketing template, then set "
                        + "CATALOGSTUDIO_WHATSAPP_SEND_ENABLED=true with PROVIDER=meta.";
            }
            return "WhatsApp send is disabled until the provider lists a Connected WABA, then set "
                    + "CATALOGSTUDIO_WHATSAPP_SEND_ENABLED=true with token, from-number, and template.";
        }
        if (!StringUtils.hasText(wa.apiToken())) {
            return "meta".equals(provider)
                    ? "WhatsApp API token missing (Meta permanent system-user token)."
                    : "WhatsApp API token missing (Zoho agent API key).";
        }
        if (!StringUtils.hasText(wa.apiUrl())) {
            return "WhatsApp API URL missing.";
        }
        if (("zoho".equals(provider) || "meta".equals(provider)) && !StringUtils.hasText(wa.fromNumber())) {
            return "meta".equals(provider)
                    ? "WhatsApp from-number missing (Meta phone number id)."
                    : "WhatsApp from-number missing (WABA phone).";
        }
        if ("zoho".equals(provider)
                && !StringUtils.hasText(wa.templateAlias())
                && !StringUtils.hasText(wa.templateKey())) {
            return "WhatsApp template name/alias missing.";
        }
        return "WhatsApp is not fully configured.";
    }

    /**
     * Sends using the default env template (single body variable). Prefer
     * {@link #sendTemplate(String, WhatsAppTemplateSend)} for dynamic per-campaign Meta templates.
     */
    public String sendText(String mobile, String body) {
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        String templateName = wa != null && StringUtils.hasText(wa.templateAlias())
                ? wa.templateAlias().trim()
                : (wa != null && StringUtils.hasText(wa.templateKey()) ? wa.templateKey().trim() : "");
        String language = wa != null && StringUtils.hasText(wa.templateLanguage())
                ? wa.templateLanguage().trim()
                : "en";
        if (!StringUtils.hasText(templateName) && !"bearer".equals(providerKey(wa))) {
            return "WhatsApp template name missing (set provider_template_name or CATALOGSTUDIO_WHATSAPP_TEMPLATE_ALIAS)";
        }
        return sendTemplate(mobile, WhatsAppTemplateSend.singleBody(templateName, language, body));
    }

    /**
     * Meta marketing limit: 1 image header per standard template, or 2–10 images via carousel cards.
     * Catalog Studio carousel template is fixed at {@value #PROMO_CAROUSEL_CARDS} cards.
     */
    public static final int PROMO_CAROUSEL_CARDS = 5;
    /** Max product photos used on WhatsApp (carousel). Email may still allow more. */
    public static final int PROMO_WHATSAPP_IMAGE_MAX = 5;

    /**
     * Prefer media/carousel templates when HTTPS image URLs are available; otherwise text promo.
     *
     * @param imageHttpsUrls public HTTPS image links (1–5 used for WhatsApp)
     * @param urlPathSuffix  path appended to https://catalogstudio.in/ for the URL button (no leading slash required)
     */
    public String sendPromoOffer(
            String mobile,
            String sellerOrGreeting,
            List<String> imageHttpsUrls,
            String urlPathSuffix
    ) {
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        if (!configured() || wa == null) {
            return capabilityMessage();
        }
        if (!"meta".equals(providerKey(wa))) {
            return sendText(mobile, sellerOrGreeting);
        }
        String greeting = StringUtils.hasText(sellerOrGreeting) ? sellerOrGreeting.trim() : "Seller";
        if (greeting.length() > 60) {
            greeting = greeting.substring(0, 60);
        }
        String path = normalizeUrlPath(urlPathSuffix);
        List<String> images = sanitizeImageLinks(imageHttpsUrls);
        if (images.isEmpty()) {
            return sendText(mobile, greeting);
        }
        if (images.size() == 1) {
            String template = StringUtils.hasText(wa.promoMediaTemplateAlias())
                    ? wa.promoMediaTemplateAlias().trim()
                    : "catalog_studio_promo_media";
            return sendMetaMediaPromo(wa, mobile, template, greeting, images.get(0), path);
        }
        String carousel = StringUtils.hasText(wa.promoCarouselTemplateAlias())
                ? wa.promoCarouselTemplateAlias().trim()
                : "catalog_studio_promo_carousel5";
        List<String> cards = padToCarousel(images);
        return sendMetaCarouselPromo(wa, mobile, carousel, greeting, cards, path);
    }

    private String sendMetaMediaPromo(
            CatalogStudioProperties.Whatsapp wa,
            String mobile,
            String templateName,
            String bodyParam,
            String imageLink,
            String urlPath
    ) {
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        try {
            String to = digits.startsWith("91") && digits.length() >= 12 ? digits : indianDigits(digits);
            String language = StringUtils.hasText(wa.templateLanguage()) ? wa.templateLanguage().trim() : "en";
            StringBuilder json = new StringBuilder(900);
            json.append("{\"messaging_product\":\"whatsapp\",\"to\":").append(toJsonString(to))
                    .append(",\"type\":\"template\",\"template\":{")
                    .append("\"name\":").append(toJsonString(templateName))
                    .append(",\"language\":{\"code\":").append(toJsonString(language)).append('}')
                    .append(",\"components\":[")
                    .append("{\"type\":\"header\",\"parameters\":[{\"type\":\"image\",\"image\":{\"link\":")
                    .append(toJsonString(imageLink)).append("}}]}")
                    .append(",{\"type\":\"body\",\"parameters\":[{\"type\":\"text\",\"text\":")
                    .append(toJsonString(bodyParam)).append("}]}")
                    .append(",{\"type\":\"button\",\"sub_type\":\"url\",\"index\":\"0\",\"parameters\":[{\"type\":\"text\",\"text\":")
                    .append(toJsonString(urlPath)).append("}]}")
                    .append("]}}");
            return postMetaJson(wa, json.toString());
        } catch (Exception ex) {
            log.warn("WhatsApp media promo failed to {}: {}", mobile, ex.toString());
            return "WhatsApp media promo send failed";
        }
    }

    private String sendMetaCarouselPromo(
            CatalogStudioProperties.Whatsapp wa,
            String mobile,
            String templateName,
            String bodyParam,
            List<String> imageLinks,
            String urlPath
    ) {
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        try {
            String to = digits.startsWith("91") && digits.length() >= 12 ? digits : indianDigits(digits);
            String language = StringUtils.hasText(wa.templateLanguage()) ? wa.templateLanguage().trim() : "en";
            StringBuilder json = new StringBuilder(2200);
            json.append("{\"messaging_product\":\"whatsapp\",\"to\":").append(toJsonString(to))
                    .append(",\"type\":\"template\",\"template\":{")
                    .append("\"name\":").append(toJsonString(templateName))
                    .append(",\"language\":{\"code\":").append(toJsonString(language)).append('}')
                    .append(",\"components\":[")
                    .append("{\"type\":\"body\",\"parameters\":[{\"type\":\"text\",\"text\":")
                    .append(toJsonString(bodyParam)).append("}]}")
                    .append(",{\"type\":\"carousel\",\"cards\":[");
            for (int i = 0; i < imageLinks.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append("{\"card_index\":").append(i).append(",\"components\":[")
                        .append("{\"type\":\"header\",\"parameters\":[{\"type\":\"image\",\"image\":{\"link\":")
                        .append(toJsonString(imageLinks.get(i))).append("}}]}")
                        .append(",{\"type\":\"button\",\"sub_type\":\"url\",\"index\":\"0\",\"parameters\":[{\"type\":\"text\",\"text\":")
                        .append(toJsonString(urlPath)).append("}]}")
                        .append("]}");
            }
            json.append("]}]}}");
            return postMetaJson(wa, json.toString());
        } catch (Exception ex) {
            log.warn("WhatsApp carousel promo failed to {}: {}", mobile, ex.toString());
            return "WhatsApp carousel promo send failed";
        }
    }

    private String postMetaJson(CatalogStudioProperties.Whatsapp wa, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(metaMessagesUrl(wa)))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + wa.apiToken().trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            String detail = truncate(response.body());
            log.warn("Meta WhatsApp promo HTTP {}: {}", response.statusCode(), detail);
            return "WhatsApp provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        return null;
    }

    private static List<String> sanitizeImageLinks(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(PROMO_WHATSAPP_IMAGE_MAX);
        for (String url : urls) {
            if (!StringUtils.hasText(url)) {
                continue;
            }
            String trimmed = url.trim();
            if (!(trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
                continue;
            }
            // Meta prefers HTTPS for template media links.
            if (trimmed.startsWith("http://")) {
                trimmed = "https://" + trimmed.substring("http://".length());
            }
            out.add(trimmed);
            if (out.size() >= PROMO_WHATSAPP_IMAGE_MAX) {
                break;
            }
        }
        return out;
    }

    private static List<String> padToCarousel(List<String> images) {
        List<String> cards = new ArrayList<>(PROMO_CAROUSEL_CARDS);
        for (int i = 0; i < PROMO_CAROUSEL_CARDS; i++) {
            cards.add(images.get(Math.min(i, images.size() - 1)));
        }
        return cards;
    }

    private static String normalizeUrlPath(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "promo";
        }
        String path = raw.trim();
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (path.isBlank()) {
            return "promo";
        }
        return path.length() > 200 ? path.substring(0, 200) : path;
    }

    /**
     * WhatsApp OTP requires a dedicated Meta Authentication template
     * ({@code CATALOGSTUDIO_WHATSAPP_OTP_TEMPLATE_ALIAS}). Promo/marketing templates must not be reused —
     * Meta returns HTTP 400 Invalid parameter for OTP codes in marketing templates.
     */
    public boolean otpConfigured() {
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        return configured() && wa != null && StringUtils.hasText(wa.otpTemplateAlias());
    }

    public String otpCapabilityMessage() {
        if (otpConfigured()) {
            return "WhatsApp OTP is ready.";
        }
        if (!configured()) {
            return capabilityMessage();
        }
        return "WhatsApp OTP needs a Meta Authentication template. Set "
                + "CATALOGSTUDIO_WHATSAPP_OTP_TEMPLATE_ALIAS (do not reuse the promo template). "
                + "Until then use SMS or email OTP.";
    }

    /** OTP via dedicated Meta Authentication / Zoho OTP template. Returns null on success. */
    public String sendOtp(String mobile, String code) {
        if (!otpConfigured()) {
            return otpCapabilityMessage();
        }
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        String language = StringUtils.hasText(wa.otpTemplateLanguage())
                ? wa.otpTemplateLanguage().trim()
                : (StringUtils.hasText(wa.templateLanguage()) ? wa.templateLanguage().trim() : "en");
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        try {
            String err = "meta".equals(providerKey(wa))
                    ? sendMetaAuthOtp(wa, digits, wa.otpTemplateAlias().trim(), language, code)
                    : sendTemplate(mobile, WhatsAppTemplateSend.singleBody(wa.otpTemplateAlias().trim(), language, code));
            if (err != null && err.contains("HTTP 400")) {
                return "WhatsApp could not send the OTP (template rejected). Use SMS or email OTP instead.";
            }
            return err;
        } catch (Exception ex) {
            log.warn("WhatsApp OTP send failed to {}: {}", mobile, ex.toString());
            return "WhatsApp OTP send failed";
        }
    }

    /**
     * Meta Authentication templates require the OTP in both body and button (copy-code / URL) params.
     */
    private String sendMetaAuthOtp(
            CatalogStudioProperties.Whatsapp wa,
            String digits,
            String templateName,
            String language,
            String code
    ) throws Exception {
        if (!StringUtils.hasText(wa.fromNumber())) {
            return "WhatsApp phone number id not configured";
        }
        String to = digits.startsWith("91") && digits.length() >= 12 ? digits : indianDigits(digits);
        String safeCode = code == null ? "" : code.trim();
        StringBuilder json = new StringBuilder(720);
        json.append("{\"messaging_product\":\"whatsapp\",\"to\":").append(toJsonString(to))
                .append(",\"type\":\"template\",\"template\":{")
                .append("\"name\":").append(toJsonString(templateName))
                .append(",\"language\":{\"code\":").append(toJsonString(language)).append('}')
                .append(",\"components\":[")
                .append("{\"type\":\"body\",\"parameters\":[{\"type\":\"text\",\"text\":")
                .append(toJsonString(safeCode)).append("}]}")
                .append(",{\"type\":\"button\",\"sub_type\":\"url\",\"index\":\"0\",\"parameters\":[{\"type\":\"text\",\"text\":")
                .append(toJsonString(safeCode)).append("}]}")
                .append("]}}");
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(metaMessagesUrl(wa)))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + wa.apiToken().trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.toString().getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            String detail = truncate(response.body());
            log.warn("Meta WhatsApp OTP HTTP {}: {}", response.statusCode(), detail);
            return "WhatsApp provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        return null;
    }

    /**
     * Dynamic template send: Meta name/language/body params come from the campaign DB row (or caller).
     * Returns null on success, otherwise a skip/error reason.
     */
    public String sendTemplate(String mobile, WhatsAppTemplateSend template) {
        if (!configured()) {
            return "WhatsApp API not configured";
        }
        String digits = digitsOnly(mobile);
        if (digits.length() < 10) {
            return "User has no valid mobile number";
        }
        CatalogStudioProperties.Whatsapp wa = properties.whatsapp();
        String provider = providerKey(wa);
        try {
            return switch (provider) {
                case "meta" -> sendMetaTemplate(wa, digits, resolveTemplate(wa, template));
                case "zoho" -> sendZohoTemplate(wa, digits, resolveTemplate(wa, template));
                default -> {
                    String body = template != null && template.bodyParams() != null && !template.bodyParams().isEmpty()
                            ? template.bodyParams().get(0)
                            : "";
                    yield sendBearer(wa, digits, body);
                }
            };
        } catch (Exception ex) {
            log.warn("WhatsApp send failed to {}: {}", mobile, ex.toString());
            return "WhatsApp send failed";
        }
    }

    private WhatsAppTemplateSend resolveTemplate(
            CatalogStudioProperties.Whatsapp wa, WhatsAppTemplateSend template
    ) {
        String name = template != null && StringUtils.hasText(template.templateName())
                ? template.templateName().trim()
                : (StringUtils.hasText(wa.templateAlias())
                        ? wa.templateAlias().trim()
                        : (StringUtils.hasText(wa.templateKey()) ? wa.templateKey().trim() : ""));
        String language = template != null && StringUtils.hasText(template.language())
                ? template.language().trim()
                : (StringUtils.hasText(wa.templateLanguage()) ? wa.templateLanguage().trim() : "en");
        List<String> params = template != null && template.bodyParams() != null
                ? template.bodyParams()
                : List.of();
        return new WhatsAppTemplateSend(name, language, params);
    }

    private String sendMetaTemplate(
            CatalogStudioProperties.Whatsapp wa, String digits, WhatsAppTemplateSend template
    ) throws Exception {
        if (!StringUtils.hasText(wa.fromNumber())) {
            return "WhatsApp phone number id not configured";
        }
        if (!StringUtils.hasText(template.templateName())) {
            return "WhatsApp Meta template name not configured";
        }
        String to = digits.startsWith("91") && digits.length() >= 12 ? digits : indianDigits(digits);
        String language = StringUtils.hasText(template.language()) ? template.language() : "en";

        StringBuilder json = new StringBuilder(640);
        json.append("{\"messaging_product\":\"whatsapp\",\"to\":").append(toJsonString(to))
                .append(",\"type\":\"template\",\"template\":{")
                .append("\"name\":").append(toJsonString(template.templateName()))
                .append(",\"language\":{\"code\":").append(toJsonString(language)).append('}');

        List<String> params = sanitizeParams(template.bodyParams());
        if (!params.isEmpty()) {
            json.append(",\"components\":[{\"type\":\"body\",\"parameters\":[");
            for (int i = 0; i < params.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append("{\"type\":\"text\",\"text\":").append(toJsonString(params.get(i))).append('}');
            }
            json.append("]}]");
        }
        json.append("}}");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(metaMessagesUrl(wa)))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + wa.apiToken().trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.toString().getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            String detail = truncate(response.body());
            log.warn("Meta WhatsApp HTTP {}: {}", response.statusCode(), detail);
            return "WhatsApp provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        return null;
    }

    private String sendZohoTemplate(
            CatalogStudioProperties.Whatsapp wa, String digits, WhatsAppTemplateSend template
    ) throws Exception {
        if (!StringUtils.hasText(wa.fromNumber())) {
            return "WhatsApp from number not configured";
        }
        if (!StringUtils.hasText(template.templateName())) {
            return "WhatsApp Zoho template alias/key not configured";
        }
        String to = digits.startsWith("+") ? digits : ("+" + digits);
        String from = wa.fromNumber().trim();
        if (!from.startsWith("+")) {
            from = "+" + from;
        }
        String body = template.bodyParams() != null && !template.bodyParams().isEmpty()
                ? String.join(" ", sanitizeParams(template.bodyParams()))
                : "";
        String mergeField = StringUtils.hasText(wa.mergeBodyField()) ? wa.mergeBodyField().trim() : "body";

        StringBuilder json = new StringBuilder(320);
        json.append("{\"from\":").append(toJsonString(from))
                .append(",\"to\":").append(toJsonString(to))
                .append(",\"template_alias\":").append(toJsonString(template.templateName()))
                .append(",\"merge_info\":{")
                .append(toJsonString(mergeField)).append(':').append(toJsonString(body))
                .append("}}");

        String auth = wa.apiToken().trim();
        if (!auth.regionMatches(true, 0, "Zoho-enczapikey", 0, "Zoho-enczapikey".length())) {
            auth = "Zoho-enczapikey " + auth;
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(wa.apiUrl().trim()))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", auth)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.toString().getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            String detail = truncate(response.body());
            log.warn("Zoho WhatsApp HTTP {}: {}", response.statusCode(), detail);
            return "WhatsApp provider returned HTTP " + response.statusCode() + ": " + detail;
        }
        return null;
    }

    private String sendBearer(CatalogStudioProperties.Whatsapp wa, String digits, String body)
            throws Exception {
        String json = "{\"to\":\"" + digits + "\",\"body\":" + toJsonString(body) + "}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(wa.apiUrl().trim()))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + wa.apiToken().trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.getBytes(StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            return "WhatsApp provider returned HTTP " + response.statusCode()
                    + ": " + truncate(response.body());
        }
        return null;
    }

    private static String metaMessagesUrl(CatalogStudioProperties.Whatsapp wa) {
        String base = wa.apiUrl().trim().replaceAll("/+$", "");
        String phoneId = wa.fromNumber().trim();
        if (base.contains("{phone_number_id}")) {
            return base.replace("{phone_number_id}", phoneId);
        }
        if (base.endsWith("/messages")) {
            return base;
        }
        return base + "/" + phoneId + "/messages";
    }

    private static List<String> sanitizeParams(List<String> params) {
        if (params == null || params.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(params.size());
        for (String p : params) {
            if (p == null) {
                continue;
            }
            // Meta rejects newlines / tabs in template parameters.
            String cleaned = p.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
            if (!cleaned.isEmpty()) {
                out.add(cleaned);
            }
        }
        return out;
    }

    private static String providerKey(CatalogStudioProperties.Whatsapp wa) {
        if (wa == null || wa.provider() == null) {
            return "meta";
        }
        return wa.provider().trim().toLowerCase();
    }

    private static String indianDigits(String digits) {
        if (digits.length() == 10) {
            return "91" + digits;
        }
        return digits;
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

    private static String toJsonString(String value) {
        String escaped = value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
        return "\"" + escaped + "\"";
    }
}
