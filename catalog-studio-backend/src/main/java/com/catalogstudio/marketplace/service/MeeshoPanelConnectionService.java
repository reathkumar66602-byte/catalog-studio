package com.catalogstudio.marketplace.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.dto.MeeshoPanelConnectRequest;
import com.catalogstudio.marketplace.dto.MeeshoPanelConnectionResponse;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
import com.catalogstudio.marketplace.meesho.MeeshoPanelClient;
import com.catalogstudio.marketplace.meesho.MeeshoPanelClient.AuthResult;
import com.catalogstudio.marketplace.meesho.MeeshoPanelSession;
import com.catalogstudio.marketplace.repository.MarketplaceChannelOrderRepository;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Base.com-style Meesho connector: Supplier Panel email + password.
 * Catalog Studio remains stock source of truth; sync pushes/pulls via {@link MeeshoPanelClient}.
 */
@Service
@RequiredArgsConstructor
public class MeeshoPanelConnectionService {

    public static final String MARKETPLACE = "MEESHO";
    public static final String TYPE_PANEL_LOGIN = "PANEL_LOGIN";

    private final MarketplaceConnectionRepository connectionRepository;
    private final MarketplaceChannelOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final MeeshoPanelClient meeshoPanelClient;
    private final CredentialCrypto credentialCrypto;

    @Transactional(readOnly = true)
    public MeeshoPanelConnectionResponse status(Long userId) {
        return connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .filter(c -> TYPE_PANEL_LOGIN.equalsIgnoreCase(c.getConnectionType()))
                .map(c -> toResponse(c, userId))
                .orElseGet(() -> new MeeshoPanelConnectionResponse(
                        null,
                        MARKETPLACE,
                        TYPE_PANEL_LOGIN,
                        ConnectionStatus.NOT_CONNECTED.name(),
                        null,
                        null,
                        false,
                        false,
                        false,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        0));
    }

    @Transactional
    public MeeshoPanelConnectionResponse connect(Long userId, MeeshoPanelConnectRequest request) {
        String email = request.email().trim().toLowerCase();
        String password = request.password();
        AuthResult auth = meeshoPanelClient.authenticate(email, password);

        // Hard password reject — do not save.
        if (!auth.success()
                && auth.message() != null
                && auth.message().toLowerCase().contains("rejected email/password")) {
            throw ApiException.badRequest(auth.message());
        }

        Map<String, Object> config = new HashMap<>();
        config.put("email", email);
        config.put("passwordEnc", credentialCrypto.encryptForSeller(userId, password));
        config.put("accountLabel", StringUtils.hasText(request.accountLabel())
                ? request.accountLabel().trim()
                : "Meesho main");
        config.put("syncEnabled", true);
        config.put("lastAuthAt", Instant.now().toString());

        if (auth.success() && auth.verified() && auth.session() != null) {
            config.put("liveAuthVerified", true);
            config.put("syncNote", auth.message());
            storeSession(userId, config, auth.session());
        } else {
            // Live verify failed (usually missing Indian proxy or WAF). Still store credentials
            // like Base.com pending connection — admin must set MEESHO_BROWSER_PROXY_URL.
            String detail = StringUtils.hasText(auth.message()) ? auth.message() : "live login not verified";
            config.put("liveAuthVerified", false);
            config.put(
                    "syncNote",
                    "Credentials saved, but live Meesho login is not verified yet (" + detail + "). "
                            + "Ops: set MEESHO_BROWSER_PROXY_URL to an Indian residential/ISP proxy, then Reconnect.");
        }

        MarketplaceConnection connection = connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .orElseGet(() -> MarketplaceConnection.builder()
                        .user(userRepository.getReferenceById(userId))
                        .marketplace(MARKETPLACE)
                        .build());
        connection.setConnectionType(TYPE_PANEL_LOGIN);
        connection.setStatus(ConnectionStatus.CONNECTED);
        connection.setConfigurationJson(config);
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
        return toResponse(connection, userId);
    }

    @Transactional
    public MeeshoPanelConnectionResponse disconnect(Long userId) {
        MarketplaceConnection connection = requirePanelConnection(userId);
        connection.setStatus(ConnectionStatus.NOT_CONNECTED);
        connection.setConfigurationJson(Map.of(
                "syncEnabled", false,
                "liveAuthVerified", false,
                "syncNote", "Disconnected. Re-enter Meesho Supplier Panel email + password to connect."));
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
        return toResponse(connection, userId);
    }

    @Transactional(readOnly = true)
    public MarketplaceConnection requirePanelConnection(Long userId) {
        return connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .filter(c -> TYPE_PANEL_LOGIN.equalsIgnoreCase(c.getConnectionType()))
                .filter(c -> c.getStatus() == ConnectionStatus.CONNECTED)
                .orElseThrow(() -> ApiException.badRequest(
                        "Connect Meesho Supplier Panel email + password first"));
    }

    @Transactional(readOnly = true)
    public PanelCredentials loadCredentials(MarketplaceConnection connection) {
        Map<String, Object> cfg = connection.getConfigurationJson() == null
                ? Map.of()
                : connection.getConfigurationJson();
        String email = stringVal(cfg.get("email"));
        String passwordEnc = stringVal(cfg.get("passwordEnc"));
        if (!StringUtils.hasText(email) || !StringUtils.hasText(passwordEnc)) {
            throw ApiException.badRequest("Meesho panel credentials missing — reconnect");
        }
        return new PanelCredentials(email, credentialCrypto.decrypt(passwordEnc), cfg);
    }

    @Transactional
    public void saveConfig(MarketplaceConnection connection, Map<String, Object> config) {
        connection.setConfigurationJson(config);
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
    }

    @Transactional
    public void persistLiveSession(MarketplaceConnection connection, AuthResult auth) {
        if (connection == null || auth == null || auth.session() == null) {
            return;
        }
        Map<String, Object> cfg = connection.getConfigurationJson() == null
                ? new HashMap<>()
                : new HashMap<>(connection.getConfigurationJson());
        cfg.put("liveAuthVerified", auth.verified());
        cfg.put("lastAuthAt", Instant.now().toString());
        cfg.put("syncNote", auth.message());
        Long userId = connection.getUser() != null ? connection.getUser().getId() : null;
        storeSession(userId, cfg, auth.session());
        connection.setStatus(ConnectionStatus.CONNECTED);
        saveConfig(connection, cfg);
    }

    public MeeshoPanelSession ensureSession(MarketplaceConnection connection) {
        MeeshoPanelSession stored = loadStoredSession(connection);
        if (stored != null
                && (StringUtils.hasText(stored.cookieHeader()) || StringUtils.hasText(stored.accessToken()))) {
            return stored;
        }
        PanelCredentials creds = loadCredentials(connection);
        AuthResult auth = meeshoPanelClient.authenticate(creds.email(), creds.password());
        if (!auth.success() || auth.session() == null) {
            Map<String, Object> cfg = new HashMap<>(creds.config());
            cfg.put("liveAuthVerified", false);
            cfg.put("syncNote", auth.message());
            connection.setStatus(ConnectionStatus.ERROR);
            saveConfig(connection, cfg);
            throw ApiException.badRequest(auth.message() == null
                    ? "Meesho panel session expired — reconnect with Supplier Panel email and password"
                    : auth.message());
        }
        persistLiveSession(connection, auth);
        return auth.session();
    }

    private MeeshoPanelConnectionResponse toResponse(MarketplaceConnection connection, Long userId) {
        Map<String, Object> cfg = connection.getConfigurationJson() == null
                ? Map.of()
                : connection.getConfigurationJson();
        long pending = orderRepository.countByUserIdAndMarketplaceAndStatusIgnoreCase(
                userId, MARKETPLACE, "PENDING");
        return new MeeshoPanelConnectionResponse(
                connection.getUuid(),
                connection.getMarketplace(),
                connection.getConnectionType(),
                connection.getStatus().name(),
                stringVal(cfg.get("accountLabel")),
                maskEmail(stringVal(cfg.get("email"))),
                StringUtils.hasText(stringVal(cfg.get("passwordEnc"))),
                boolVal(cfg.get("syncEnabled")),
                boolVal(cfg.get("liveAuthVerified")),
                stringVal(cfg.get("syncNote")),
                instantVal(cfg.get("lastAuthAt")),
                instantVal(cfg.get("lastOrdersSyncAt")),
                instantVal(cfg.get("lastStockSyncAt")),
                instantVal(cfg.get("lastLabelsSyncAt")),
                connection.getLastActivityAt(),
                pending);
    }

    /**
     * @deprecated Meesho OMS is email/password only (Base.com-style). Extension cookie sync is not a seller path.
     */
    @Transactional
    public MeeshoPanelConnectionResponse acceptExtensionSession(
            Long userId, String cookieHeader, String accessToken, String emailHint) {
        throw ApiException.badRequest(
                "Meesho OMS connects with Supplier Panel email and password in Marketplaces — extension session sync is not supported");
    }

    /** Prefer a still-valid stored cookie/token session over re-login (cloud IP is WAF-blocked). */
    public MeeshoPanelSession loadStoredSession(MarketplaceConnection connection) {
        Map<String, Object> cfg = connection.getConfigurationJson() == null
                ? Map.of()
                : connection.getConfigurationJson();
        Instant expires = instantVal(cfg.get("sessionExpiresAt"));
        if (expires != null && expires.isBefore(Instant.now().plusSeconds(60))) {
            return null;
        }
        String cookieEnc = stringVal(cfg.get("sessionCookieEnc"));
        String tokenEnc = stringVal(cfg.get("sessionTokenEnc"));
        String cookie = null;
        String token = null;
        try {
            if (StringUtils.hasText(cookieEnc)) {
                cookie = credentialCrypto.decrypt(cookieEnc);
            }
            if (StringUtils.hasText(tokenEnc)) {
                token = credentialCrypto.decrypt(tokenEnc);
            }
        } catch (RuntimeException ex) {
            return null;
        }
        if (!StringUtils.hasText(cookie) && !StringUtils.hasText(token)) {
            return null;
        }
        return new MeeshoPanelSession(
                stringVal(cfg.get("email")),
                token,
                cookie,
                expires != null ? expires : Instant.now().plus(java.time.Duration.ofHours(6)),
                Map.of("loginPath", stringVal(cfg.get("sessionSource")) == null
                        ? "stored"
                        : stringVal(cfg.get("sessionSource"))),
                boolVal(cfg.get("liveAuthVerified")));
    }

    private void storeSession(Long userId, Map<String, Object> config, MeeshoPanelSession session) {
        if (session == null) {
            return;
        }
        if (StringUtils.hasText(session.accessToken())) {
            config.put("sessionTokenPresent", true);
            config.put("sessionTokenEnc", credentialCrypto.encryptForSeller(userId, session.accessToken()));
        }
        if (StringUtils.hasText(session.cookieHeader())) {
            config.put("sessionCookiePresent", true);
            config.put("sessionCookieEnc", credentialCrypto.encryptForSeller(userId, session.cookieHeader()));
        }
        if (session.expiresAt() != null) {
            config.put("sessionExpiresAt", session.expiresAt().toString());
        }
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

    private static Instant instantVal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(String.valueOf(value));
        } catch (Exception ex) {
            return null;
        }
    }

    private static String maskEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return null;
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    public record PanelCredentials(String email, String password, Map<String, Object> config) {}
}
