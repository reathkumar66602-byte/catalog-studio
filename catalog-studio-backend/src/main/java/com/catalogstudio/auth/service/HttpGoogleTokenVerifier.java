package com.catalogstudio.auth.service;

import com.catalogstudio.common.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class HttpGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final String TOKEN_INFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token=";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public VerifiedGoogleUser verify(String idToken, String expectedClientId) {
        if (!StringUtils.hasText(idToken)) {
            throw ApiException.badRequest("Google ID token is required");
        }
        if (!StringUtils.hasText(expectedClientId)) {
            throw ApiException.badRequest("Google Sign-In is not configured on the server");
        }
        try {
            String url = TOKEN_INFO_URL + URLEncoder.encode(idToken.trim(), StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log.warn("Google tokeninfo rejected token with status {}", resp.statusCode());
                throw ApiException.unauthorized("Google sign-in token is invalid or expired");
            }
            JsonNode root = objectMapper.readTree(resp.body());
            String aud = text(root, "aud");
            if (!expectedClientId.trim().equals(aud)) {
                log.warn("Google token audience mismatch: expected={} got={}", expectedClientId, aud);
                throw ApiException.unauthorized("Google sign-in token was not issued for this application");
            }
            String iss = text(root, "iss");
            if (!"https://accounts.google.com".equals(iss) && !"accounts.google.com".equals(iss)) {
                throw ApiException.unauthorized("Invalid Google token issuer");
            }
            String expRaw = text(root, "exp");
            if (StringUtils.hasText(expRaw)) {
                long exp = Long.parseLong(expRaw);
                if (Instant.ofEpochSecond(exp).isBefore(Instant.now())) {
                    throw ApiException.unauthorized("Google sign-in token has expired");
                }
            }
            String sub = text(root, "sub");
            String email = text(root, "email");
            boolean emailVerified = "true".equalsIgnoreCase(text(root, "email_verified"));
            String name = text(root, "name");
            if (!StringUtils.hasText(sub) || !StringUtils.hasText(email)) {
                throw ApiException.unauthorized("Google account did not provide an email address");
            }
            if (!emailVerified) {
                throw ApiException.unauthorized("Your Google email address is not verified");
            }
            return new VerifiedGoogleUser(sub.trim(), email.trim().toLowerCase(), true, name);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to verify Google ID token: {}", ex.getMessage());
            throw ApiException.unauthorized("Could not verify Google sign-in. Please try again.");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode val = node.get(field);
        return val == null || val.isNull() ? "" : val.asText("");
    }
}
