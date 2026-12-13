package com.catalogstudio.marketplace.meesho;

import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Calls the Playwright meesho-browser-worker for Base.com-style Supplier Panel login.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MeeshoBrowserWorkerClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;

    @Value("${catalogstudio.internal-api-key:}")
    private String internalApiKey;

    public boolean enabled() {
        return properties.oms() != null
                && properties.oms().meesho() != null
                && properties.oms().meesho().browserWorkerConfigured();
    }

    public MeeshoPanelClient.AuthResult login(String email, String password) {
        if (!enabled()) {
            return MeeshoPanelClient.AuthResult.failed("Meesho browser worker is not configured");
        }
        String base = properties.oms().meesho().browserWorkerUrl().trim().replaceAll("/+$", "");
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "email", email == null ? "" : email.trim(),
                    "password", password == null ? "" : password));
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + "/v1/login"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (StringUtils.hasText(internalApiKey)) {
                builder.header("X-Internal-Api-Key", internalApiKey);
            }
            HttpResponse<String> response = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
            boolean ok = root.path("ok").asBoolean(false) || root.path("verified").asBoolean(false);
            String message = text(root, "message");
            if (response.statusCode() == 403) {
                log.warn("Meesho browser worker rejected internal API key");
                return MeeshoPanelClient.AuthResult.failed(
                        "Meesho browser worker unauthorized — check INTERNAL_API_KEY alignment");
            }
            if (response.statusCode() == 401) {
                return MeeshoPanelClient.AuthResult.failed(
                        StringUtils.hasText(message)
                                ? message
                                : "Meesho rejected email/password. Check Supplier Panel login.");
            }
            if (!ok || response.statusCode() >= 400) {
                log.warn("Meesho browser worker login failed HTTP {} msg={}", response.statusCode(), message);
                return MeeshoPanelClient.AuthResult.failed(
                        StringUtils.hasText(message) ? message : "Meesho browser login failed");
            }
            String token = first(text(root, "accessToken"), text(root, "token"));
            String cookieHeader = text(root, "cookieHeader");
            java.util.HashMap<String, String> attrs = new java.util.HashMap<>();
            attrs.put("loginPath", "browser-worker");
            String finalUrl = text(root, "finalUrl");
            if (StringUtils.hasText(finalUrl)) {
                attrs.put("finalUrl", finalUrl);
            }
            MeeshoPanelSession session = new MeeshoPanelSession(
                    email.trim(),
                    token,
                    cookieHeader,
                    Instant.now().plus(Duration.ofHours(6)),
                    attrs,
                    true);
            return MeeshoPanelClient.AuthResult.ok(
                    session,
                    StringUtils.hasText(message) ? message : "Meesho panel login verified via browser session");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return MeeshoPanelClient.AuthResult.failed("Meesho browser login interrupted");
        } catch (Exception ex) {
            log.warn("Meesho browser worker call failed: {}", ex.toString());
            return MeeshoPanelClient.AuthResult.failed("Meesho browser worker unavailable: " + ex.getClass().getSimpleName());
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        String value = node.get(field).asText(null);
        return StringUtils.hasText(value) ? value : null;
    }

    private static String first(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }
}
