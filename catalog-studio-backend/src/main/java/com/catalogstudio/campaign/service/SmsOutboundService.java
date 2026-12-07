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
            return switch (provider) {
                case "msg91" -> sendMsg91(sms, digits, body);
                case "zoho" -> sendZoho(sms, digits, body);
                default -> "Unsupported SMS provider: " + provider;
            };
        } catch (Exception ex) {
            log.warn("SMS send failed to {}: {}", mobile, ex.toString());
            return "SMS send failed";
        }
    }

    private String sendMsg91(CatalogStudioProperties.Sms sms, String digits, String body) throws Exception {
        String mobiles = digits.length() == 10 ? ("91" + digits) : digits;
        String templateId = StringUtils.hasText(sms.templateKey())
                ? sms.templateKey().trim()
                : sms.templateAlias().trim();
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
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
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

    private static String toJsonString(String value) {
        String escaped = value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
        return "\"" + escaped + "\"";
    }
}
