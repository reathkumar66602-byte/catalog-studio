package com.catalogstudio.marketplace.client;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.meesho.MeeshoLabelResult;
import com.catalogstudio.marketplace.meesho.MeeshoRemoteOrder;
import com.catalogstudio.marketplace.meesho.MeeshoStockUpdate;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.marketplace.service.MyntraPartnerConnectionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Myntra PPMP (MMIP v4) API client.
 * Resolves per-seller encrypted credentials first, falling back to MYNTRA_* env vars.
 * Calls execute only when MYNTRA_OMS_ENABLED=true and Merchant ID + Secret Key are present.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MyntraApiClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private final CatalogStudioProperties properties;
    private final MarketplaceConnectionRepository connectionRepository;
    private final CredentialCrypto credentialCrypto;
    private final ObjectMapper objectMapper;

    public record ResolvedCredentials(
            String merchantId,
            String secretKey,
            String warehouseId,
            String baseUrl,
            String source
    ) {
        public boolean valid() {
            return StringUtils.hasText(merchantId) && StringUtils.hasText(secretKey) && StringUtils.hasText(baseUrl);
        }
    }

    public boolean isLiveForUser(Long userId) {
        CatalogStudioProperties.Oms.Myntra cfg = properties.oms() == null ? null : properties.oms().myntra();
        if (cfg == null || !cfg.enabled()) {
            return false;
        }
        return resolve(userId).valid();
    }

    public ResolvedCredentials resolve(Long userId) {
        CatalogStudioProperties.Oms.Myntra cfg = properties.oms() == null ? null : properties.oms().myntra();
        String defaultBase = cfg != null && StringUtils.hasText(cfg.baseUrl())
                ? cfg.baseUrl().trim()
                : "https://apis.myntra.com";

        if (userId != null) {
            MarketplaceConnection conn = connectionRepository
                    .findByUserIdAndMarketplace(userId, MyntraPartnerConnectionService.MARKETPLACE)
                    .filter(c -> c.getStatus() == MarketplaceConnection.ConnectionStatus.CONNECTED)
                    .orElse(null);
            if (conn != null && conn.getConfigurationJson() != null) {
                Map<String, Object> m = conn.getConfigurationJson();
                String merchantId = str(m.get("merchantId"));
                String secretEnc = str(m.get("secretKeyEnc"));
                String warehouseId = str(m.get("warehouseId"));
                String baseUrl = StringUtils.hasText(str(m.get("apiBaseUrl"))) ? str(m.get("apiBaseUrl")) : defaultBase;
                if (StringUtils.hasText(merchantId) && StringUtils.hasText(secretEnc)) {
                    return new ResolvedCredentials(
                            merchantId,
                            credentialCrypto.decrypt(secretEnc),
                            warehouseId,
                            trimTrailingSlash(baseUrl),
                            "SELLER_DB");
                }
            }
        }

        if (cfg != null && cfg.configured()) {
            return new ResolvedCredentials(
                    cfg.merchantId().trim(),
                    cfg.secretKey().trim(),
                    cfg.warehouseId() == null ? "" : cfg.warehouseId().trim(),
                    trimTrailingSlash(defaultBase),
                    "PLATFORM_ENV");
        }
        return new ResolvedCredentials("", "", "", trimTrailingSlash(defaultBase), "NONE");
    }

    public List<MeeshoRemoteOrder> fetchOrders(Long userId) {
        ResolvedCredentials creds = requireLive(userId);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(creds.baseUrl() + "/v4/orders"))
                    .timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/json")
                    .header("X-Myntra-Merchant-Id", creds.merchantId())
                    .header("X-Myntra-Secret-Key", creds.secretKey())
                    .GET()
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Myntra orders HTTP {} body={}", response.statusCode(), truncate(response.body()));
                throw new IllegalStateException("Myntra order pull failed HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
            JsonNode list = root.path("orders");
            if (!list.isArray()) {
                list = root.path("data");
            }
            List<MeeshoRemoteOrder> out = new ArrayList<>();
            if (list.isArray()) {
                for (JsonNode n : list) {
                    Double price = n.path("price").isNumber() ? n.path("price").asDouble() : null;
                    out.add(new MeeshoRemoteOrder(
                            first(text(n, "orderId"), text(n, "order_id")),
                            first(text(n, "itemId"), text(n, "subOrderId"), ""),
                            first(text(n, "status"), "PENDING"),
                            first(text(n, "sku"), text(n, "sellerSkuCode")),
                            Math.max(1, n.path("quantity").asInt(1)),
                            text(n, "buyerName"),
                            text(n, "city"),
                            text(n, "awb"),
                            Instant.now(),
                            price,
                            objectMapper.convertValue(n, Map.class)));
                }
            }
            log.info("Myntra pulled {} order(s) (source={})", out.size(), creds.source());
            return out;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Myntra order pull interrupted", ex);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Myntra order pull error: " + ex.getMessage(), ex);
        }
    }

    public int pushStock(Long userId, List<MeeshoStockUpdate> updates) {
        if (updates == null || updates.isEmpty()) {
            return 0;
        }
        ResolvedCredentials creds = requireLive(userId);
        int ok = 0;
        for (MeeshoStockUpdate u : updates) {
            try {
                String payload = objectMapper.writeValueAsString(Map.of(
                        "sku", u.sku(),
                        "quantity", Math.max(0, u.availableQty()),
                        "warehouseId", creds.warehouseId() == null ? "" : creds.warehouseId()));
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(creds.baseUrl() + "/v4/inventory/update"))
                        .timeout(Duration.ofSeconds(20))
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .header("X-Myntra-Merchant-Id", creds.merchantId())
                        .header("X-Myntra-Secret-Key", creds.secretKey())
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    ok++;
                } else {
                    log.warn("Myntra stock push sku={} HTTP {} body={}", u.sku(), response.statusCode(), truncate(response.body()));
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                log.warn("Myntra stock push sku={} failed: {}", u.sku(), ex.getMessage());
            }
        }
        return ok;
    }

    public List<MeeshoLabelResult> fetchLabels(Long userId, List<String> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        requireLive(userId);
        // Packet-id label download maps once Myntra shares private MMIP v4 label endpoint details.
        return List.of();
    }

    private ResolvedCredentials requireLive(Long userId) {
        CatalogStudioProperties.Oms.Myntra cfg = properties.oms() == null ? null : properties.oms().myntra();
        if (cfg == null || !cfg.enabled()) {
            throw new IllegalStateException(
                    "Myntra OMS is disabled. Set MYNTRA_OMS_ENABLED=true after Myntra issues partner credentials.");
        }
        ResolvedCredentials creds = resolve(userId);
        if (!creds.valid()) {
            throw new IllegalStateException(
                    "Myntra Merchant ID / Secret Key not configured. Save them under Marketplaces → Myntra.");
        }
        return creds;
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String value = node.path(field).asText("").trim();
        return value.isEmpty() ? null : value;
    }

    private static String first(String... values) {
        for (String v : values) {
            if (StringUtils.hasText(v)) {
                return v;
            }
        }
        return null;
    }

    private static String truncate(String body) {
        if (body == null) {
            return "";
        }
        return body.length() <= 300 ? body : body.substring(0, 300) + "...";
    }
}
