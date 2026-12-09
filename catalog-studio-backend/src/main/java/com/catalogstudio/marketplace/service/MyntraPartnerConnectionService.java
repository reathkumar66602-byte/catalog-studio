package com.catalogstudio.marketplace.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.dto.MyntraPartnerConnectRequest;
import com.catalogstudio.marketplace.dto.SellerConnectionResponse;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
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
 * Per-seller Myntra PPMP (MMIP) credential storage (AES-GCM encrypted secret).
 * Live API calls turn on once Myntra issues Merchant ID + Secret Key and MYNTRA_OMS_ENABLED=true.
 */
@Service
@RequiredArgsConstructor
public class MyntraPartnerConnectionService {

    public static final String MARKETPLACE = "MYNTRA";
    public static final String TYPE_PARTNER_API = "PARTNER_API";

    private final MarketplaceConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final CredentialCrypto credentialCrypto;
    private final CatalogStudioProperties properties;

    @Transactional(readOnly = true)
    public SellerConnectionResponse status(Long userId) {
        return connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .filter(c -> TYPE_PARTNER_API.equalsIgnoreCase(c.getConnectionType()))
                .map(this::toResponse)
                .orElseGet(() -> new SellerConnectionResponse(
                        null,
                        MARKETPLACE,
                        TYPE_PARTNER_API,
                        ConnectionStatus.NOT_CONNECTED.name(),
                        null,
                        null,
                        null,
                        false,
                        defaultNote(),
                        null));
    }

    @Transactional
    public SellerConnectionResponse connect(Long userId, MyntraPartnerConnectRequest request) {
        String merchantId = request.merchantId().trim();
        String secretKey = request.secretKey().trim();
        if (merchantId.length() < 3 || secretKey.length() < 8) {
            throw ApiException.badRequest("Merchant ID or Secret Key looks too short. Use credentials issued by Myntra MMIP.");
        }

        Map<String, Object> config = new HashMap<>();
        config.put("merchantId", merchantId);
        config.put("secretKeyEnc", credentialCrypto.encrypt(secretKey));
        if (StringUtils.hasText(request.warehouseId())) {
            config.put("warehouseId", request.warehouseId().trim());
        }
        if (StringUtils.hasText(request.accountLabel())) {
            config.put("accountLabel", request.accountLabel().trim());
        }
        if (StringUtils.hasText(request.apiBaseUrl())) {
            config.put("apiBaseUrl", request.apiBaseUrl().trim());
        }
        boolean omsEnabled = properties.oms() != null
                && properties.oms().myntra() != null
                && properties.oms().myntra().enabled();
        config.put("syncEnabled", omsEnabled);
        config.put("syncNote", omsEnabled
                ? "Myntra PPMP credentials saved and MYNTRA_OMS_ENABLED=true. Ready for single-SKU inventory + order test."
                : "Myntra PPMP credentials saved (encrypted). Enable MYNTRA_OMS_ENABLED=true after Myntra activates API access.");

        MarketplaceConnection connection = connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .orElseGet(() -> MarketplaceConnection.builder()
                        .user(userRepository.getReferenceById(userId))
                        .marketplace(MARKETPLACE)
                        .build());
        connection.setConnectionType(TYPE_PARTNER_API);
        connection.setStatus(ConnectionStatus.CONNECTED);
        connection.setConfigurationJson(config);
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
        return toResponse(connection);
    }

    @Transactional
    public SellerConnectionResponse disconnect(Long userId) {
        MarketplaceConnection connection = connectionRepository.findByUserIdAndMarketplace(userId, MARKETPLACE)
                .orElseThrow(() -> ApiException.notFound("No Myntra partner API connection"));
        connection.setStatus(ConnectionStatus.NOT_CONNECTED);
        connection.setConfigurationJson(Map.of(
                "syncEnabled", false,
                "syncNote", "Disconnected. Re-enter Merchant ID + Secret Key to connect again."));
        connection.setLastActivityAt(Instant.now());
        connectionRepository.save(connection);
        return toResponse(connection);
    }

    private SellerConnectionResponse toResponse(MarketplaceConnection c) {
        Map<String, Object> cfg = c.getConfigurationJson() == null ? Map.of() : c.getConfigurationJson();
        String merchantId = str(cfg.get("merchantId"));
        return new SellerConnectionResponse(
                c.getUuid(),
                c.getMarketplace(),
                c.getConnectionType(),
                c.getStatus().name(),
                str(cfg.get("accountLabel")),
                mask(merchantId),
                str(cfg.get("warehouseId")),
                StringUtils.hasText(str(cfg.get("secretKeyEnc"))),
                str(cfg.get("syncNote")),
                c.getLastActivityAt());
    }

    private String defaultNote() {
        boolean omsEnabled = properties.oms() != null
                && properties.oms().myntra() != null
                && properties.oms().myntra().enabled();
        return omsEnabled
                ? "MYNTRA_OMS_ENABLED=true. Enter your Merchant ID, Secret Key, and Warehouse ID to connect."
                : "Waiting on Myntra MMIP partner credentials (Merchant ID + Secret Key + Warehouse ID). Save them here once issued.";
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String mask(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        if (value.length() <= 6) {
            return "****";
        }
        return value.substring(0, 3) + "…" + value.substring(value.length() - 3);
    }
}
