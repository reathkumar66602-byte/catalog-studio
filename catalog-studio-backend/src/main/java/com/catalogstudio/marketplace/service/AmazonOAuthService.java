package com.catalogstudio.marketplace.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.dto.AmazonOAuthContinueRequest;
import com.catalogstudio.marketplace.dto.AmazonOAuthContinueResponse;
import com.catalogstudio.marketplace.dto.AmazonOAuthStartResponse;
import com.catalogstudio.marketplace.dto.AmazonSpApiConnectionResponse;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.security.JwtService;
import com.catalogstudio.user.repository.UserRepository;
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
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Website authorization workflow for Catalog Studio's public SP-API app.
 * Platform owns LWA Client ID/Secret; each seller stores only their refresh token.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AmazonOAuthService {

    private static final String LWA_TOKEN = "https://api.amazon.com/auth/o2/token";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private final CatalogStudioProperties properties;
    private final JwtService jwtService;
    private final MarketplaceConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final CredentialCrypto credentialCrypto;
    private final ObjectMapper objectMapper;
    private final AmazonSpApiConnectionService connectionService;

    public AmazonOAuthStartResponse start(Long userId) {
        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.oauthReady()) {
            return new AmazonOAuthStartResponse(
                    false,
                    null,
                    "Amazon OAuth is not enabled yet. Set AMAZON_OMS_ENABLED, LWA Client ID/Secret, and AMAZON_APPLICATION_ID.");
        }
        String state = jwtService.createAmazonOAuthState(userId, null);
        return new AmazonOAuthStartResponse(true, buildConsentUrl(cfg, state), null);
    }

    public AmazonOAuthContinueResponse continueFromLoginUri(Long userId, AmazonOAuthContinueRequest request) {
        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.oauthReady()) {
            throw ApiException.badRequest("Amazon OAuth is not configured on the server.");
        }
        if (!isTrustedAmazonCallback(request.amazonCallbackUri())) {
            throw ApiException.badRequest("Untrusted amazon_callback_uri");
        }
        String state = jwtService.createAmazonOAuthState(userId, request.sellingPartnerId());
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(request.amazonCallbackUri().trim())
                .queryParam("amazon_state", request.amazonState().trim())
                .queryParam("state", state)
                .queryParam("redirect_uri", cfg.redirectUri().trim());
        boolean draft = cfg.draft()
                || "beta".equalsIgnoreCase(request.version() == null ? "" : request.version().trim());
        if (draft) {
            builder.queryParam("version", "beta");
        }
        return new AmazonOAuthContinueResponse(builder.build(true).toUriString());
    }

    @Transactional
    public String handleCallback(String state, String sellingPartnerId, String spapiOauthCode) {
        String dashboard = properties.cors().publicAppOrigin() + "/marketplaces";
        if (!StringUtils.hasText(state) || !StringUtils.hasText(spapiOauthCode)) {
            return dashboard + "?amazon=error&reason=missing_params";
        }
        long userId;
        try {
            userId = jwtService.requireAmazonOAuthUserId(state.trim());
        } catch (RuntimeException ex) {
            log.warn("Amazon OAuth state rejected: {}", ex.getMessage());
            return dashboard + "?amazon=error&reason=invalid_state";
        }

        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.oauthReady()) {
            return dashboard + "?amazon=error&reason=oauth_not_ready";
        }

        String sellerId = StringUtils.hasText(sellingPartnerId)
                ? sellingPartnerId.trim()
                : jwtService.amazonOAuthSellingPartnerId(state.trim());

        try {
            String refreshToken = exchangeAuthorizationCode(cfg, spapiOauthCode.trim());
            saveOAuthConnection(userId, cfg, refreshToken, sellerId);
            log.info("Amazon OAuth connected userId={} sellerId={}", userId, sellerId);
            return dashboard + "?amazon=connected";
        } catch (Exception ex) {
            log.warn("Amazon OAuth token exchange failed userId={}: {}", userId, ex.toString());
            return dashboard + "?amazon=error&reason=token_exchange";
        }
    }

    public AmazonSpApiConnectionResponse statusWithOAuth(Long userId) {
        AmazonSpApiConnectionResponse base = connectionService.status(userId);
        // Connection response itself is unchanged; oauth readiness is exposed via start().
        return base;
    }

    public boolean oauthReady() {
        return properties.oms().amazon().oauthReady();
    }

    private String buildConsentUrl(CatalogStudioProperties.Oms.Amazon cfg, String state) {
        String base = cfg.consentBaseUrl().trim().replaceAll("/+$", "");
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(base + "/apps/authorize/consent")
                .queryParam("application_id", cfg.applicationId().trim())
                .queryParam("state", state)
                .queryParam("redirect_uri", cfg.redirectUri().trim());
        if (cfg.draft()) {
            builder.queryParam("version", "beta");
        }
        return builder.build(true).toUriString();
    }

    private String exchangeAuthorizationCode(CatalogStudioProperties.Oms.Amazon cfg, String code) throws Exception {
        String form = "grant_type=authorization_code"
                + "&code=" + enc(code)
                + "&redirect_uri=" + enc(cfg.redirectUri().trim())
                + "&client_id=" + enc(cfg.clientId().trim())
                + "&client_secret=" + enc(cfg.clientSecret().trim());
        HttpRequest request = HttpRequest.newBuilder(URI.create(LWA_TOKEN))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("LWA HTTP " + response.statusCode() + " " + truncate(response.body()));
        }
        JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
        String refresh = text(root, "refresh_token");
        if (!StringUtils.hasText(refresh)) {
            throw new IllegalStateException("LWA refresh_token missing");
        }
        return refresh.trim();
    }

    private void saveOAuthConnection(
            long userId,
            CatalogStudioProperties.Oms.Amazon cfg,
            String refreshToken,
            String sellerId) {
        Map<String, Object> config = new HashMap<>();
        config.put("clientId", cfg.clientId().trim());
        config.put("clientSecretEnc", credentialCrypto.encryptForSeller(userId, cfg.clientSecret()));
        config.put("refreshTokenEnc", credentialCrypto.encryptForSeller(userId, refreshToken));
        config.put("marketplaceId", StringUtils.hasText(cfg.marketplaceId())
                ? cfg.marketplaceId().trim()
                : AmazonSpApiConnectionService.DEFAULT_MARKETPLACE_ID);
        if (StringUtils.hasText(sellerId)) {
            config.put("sellerId", sellerId.trim());
        }
        config.put("sandbox", cfg.sandbox());
        config.put("accountLabel", "Amazon Seller Central");
        config.put("syncEnabled", true);
        config.put("credentialSource", "OAUTH");
        config.put("syncNote", cfg.sandbox()
                ? "Connected via Amazon OAuth (Sandbox API)."
                : "Connected via Amazon OAuth (Production API). OMS can sync orders and stock.");

        MarketplaceConnection connection = connectionRepository
                .findByUserIdAndMarketplace(userId, AmazonSpApiConnectionService.MARKETPLACE)
                .orElseGet(() -> MarketplaceConnection.builder()
                        .user(userRepository.getReferenceById(userId))
                        .marketplace(AmazonSpApiConnectionService.MARKETPLACE)
                        .build());
        connection.setConnectionType(AmazonSpApiConnectionService.TYPE_SP_API);
        connection.setStatus(ConnectionStatus.CONNECTED);
        connection.setConfigurationJson(config);
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
    }

    private static boolean isTrustedAmazonCallback(String uri) {
        if (!StringUtils.hasText(uri)) {
            return false;
        }
        try {
            URI parsed = URI.create(uri.trim());
            String host = parsed.getHost() == null ? "" : parsed.getHost().toLowerCase();
            return "https".equalsIgnoreCase(parsed.getScheme())
                    && (host.equals("amazon.com")
                    || host.endsWith(".amazon.com")
                    || host.equals("amazon.in")
                    || host.endsWith(".amazon.in")
                    || host.equals("sellercentral.amazon.com")
                    || host.equals("sellercentral.amazon.in"));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private static String truncate(String body) {
        if (body == null) {
            return "";
        }
        return body.length() <= 240 ? body : body.substring(0, 240);
    }
}
