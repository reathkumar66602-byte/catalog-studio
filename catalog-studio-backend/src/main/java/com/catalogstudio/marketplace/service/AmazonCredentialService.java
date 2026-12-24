package com.catalogstudio.marketplace.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.user.repository.UserRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Base.com-style Amazon credentials: prefer each seller's saved SP-API LWA connection,
 * then fall back to env/property-file credentials for platform OMS ops.
 */
@Service
@RequiredArgsConstructor
public class AmazonCredentialService {

    private final CatalogStudioProperties properties;
    private final MarketplaceConnectionRepository connectionRepository;
    private final CredentialCrypto credentialCrypto;

    public record ResolvedCredentials(
            String clientId,
            String clientSecret,
            String refreshToken,
            String marketplaceId,
            String sellerId,
            boolean sandbox,
            String source
    ) {
        public boolean configured() {
            return StringUtils.hasText(clientId)
                    && StringUtils.hasText(clientSecret)
                    && StringUtils.hasText(refreshToken);
        }

        public String cacheKey() {
            return clientId + "|" + refreshToken + "|" + sandbox;
        }
    }

    public boolean hasUserConnection(Long userId) {
        return findUserConnection(userId).isPresent();
    }

    public ResolvedCredentials resolve(Long userId) {
        Optional<ResolvedCredentials> own = credentialsFromConnection(findUserConnection(userId).orElse(null));
        if (own.isPresent()) {
            return own.get();
        }

        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (cfg.configured()) {
            return fromProperties(cfg);
        }

        throw ApiException.badRequest(
                "Connect Amazon SP-API credentials first (LWA Client ID, Secret, and Refresh Token), "
                        + "or configure AMAZON_LWA_* env for platform OMS.");
    }

    public boolean canResolve(Long userId) {
        try {
            return resolve(userId).configured();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * Ensures a marketplace_connections row exists for Amazon sync runs.
     * Uses the seller connection when present; otherwise materializes an env-backed row.
     */
    @Transactional
    public MarketplaceConnection requireConnection(Long userId, UserRepository users) {
        Optional<MarketplaceConnection> existing = findUserConnection(userId);
        if (existing.isPresent()) {
            return existing.get();
        }

        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.configured()) {
            throw ApiException.badRequest(
                    "Connect Amazon SP-API credentials before syncing (or set AMAZON_LWA_* in env).");
        }

        MarketplaceConnection connection = connectionRepository
                .findByUserIdAndMarketplace(userId, AmazonSpApiConnectionService.MARKETPLACE)
                .orElseGet(() -> MarketplaceConnection.builder()
                        .user(users.getReferenceById(userId))
                        .marketplace(AmazonSpApiConnectionService.MARKETPLACE)
                        .build());
        connection.setConnectionType(AmazonSpApiConnectionService.TYPE_SP_API);
        connection.setStatus(ConnectionStatus.CONNECTED);
        Map<String, Object> json = new HashMap<>();
        json.put("credentialSource", "PROPERTY_FILE");
        json.put("syncEnabled", true);
        json.put("clientId", cfg.clientId().trim());
        json.put("clientSecretEnc", credentialCrypto.encryptForSeller(userId, cfg.clientSecret()));
        json.put("refreshTokenEnc", credentialCrypto.encryptForSeller(userId, cfg.refreshToken()));
        json.put("marketplaceId", StringUtils.hasText(cfg.marketplaceId())
                ? cfg.marketplaceId().trim()
                : AmazonSpApiConnectionService.DEFAULT_MARKETPLACE_ID);
        if (StringUtils.hasText(cfg.sellerId())) {
            json.put("sellerId", cfg.sellerId().trim());
        }
        json.put("sandbox", cfg.sandbox());
        json.put("accountLabel", "Property-file Amazon (platform OMS)");
        json.put("syncNote", "Live OMS using property/env credentials.");
        connection.setConfigurationJson(json);
        return connectionRepository.save(connection);
    }

    private Optional<MarketplaceConnection> findUserConnection(Long userId) {
        return connectionRepository
                .findByUserIdAndMarketplace(userId, AmazonSpApiConnectionService.MARKETPLACE)
                .filter(c -> AmazonSpApiConnectionService.TYPE_SP_API.equalsIgnoreCase(c.getConnectionType()))
                .filter(c -> c.getStatus() == ConnectionStatus.CONNECTED)
                .filter(c -> credentialsFromConnection(c).isPresent());
    }

    private Optional<ResolvedCredentials> credentialsFromConnection(MarketplaceConnection connection) {
        if (connection == null) {
            return Optional.empty();
        }
        Map<String, Object> json = connection.getConfigurationJson() == null
                ? Map.of()
                : connection.getConfigurationJson();
        String clientId = stringVal(json.get("clientId"));
        String secret = decryptMaybe(stringVal(json.get("clientSecretEnc")), stringVal(json.get("clientSecret")));
        String refresh = decryptMaybe(stringVal(json.get("refreshTokenEnc")), stringVal(json.get("refreshToken")));
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(secret) || !StringUtils.hasText(refresh)) {
            return Optional.empty();
        }
        String marketplaceId = stringVal(json.get("marketplaceId"));
        if (!StringUtils.hasText(marketplaceId)) {
            marketplaceId = AmazonSpApiConnectionService.DEFAULT_MARKETPLACE_ID;
        }
        boolean sandbox = json.get("sandbox") == null || boolVal(json.get("sandbox"));
        return Optional.of(new ResolvedCredentials(
                clientId.trim(),
                secret,
                refresh,
                marketplaceId.trim(),
                stringVal(json.get("sellerId")),
                sandbox,
                "CONNECTION_DB"));
    }

    private ResolvedCredentials fromProperties(CatalogStudioProperties.Oms.Amazon cfg) {
        return new ResolvedCredentials(
                cfg.clientId().trim(),
                cfg.clientSecret(),
                cfg.refreshToken(),
                StringUtils.hasText(cfg.marketplaceId())
                        ? cfg.marketplaceId().trim()
                        : AmazonSpApiConnectionService.DEFAULT_MARKETPLACE_ID,
                StringUtils.hasText(cfg.sellerId()) ? cfg.sellerId().trim() : null,
                cfg.sandbox(),
                "PROPERTY_FILE");
    }

    private String decryptMaybe(String encrypted, String plainFallback) {
        if (StringUtils.hasText(encrypted)) {
            try {
                return credentialCrypto.decrypt(encrypted);
            } catch (RuntimeException ex) {
                return null;
            }
        }
        return StringUtils.hasText(plainFallback) ? plainFallback : null;
    }

    private static String stringVal(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean boolVal(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }
}
