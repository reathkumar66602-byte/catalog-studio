package com.catalogstudio.marketplace.client;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.meesho.MeeshoLabelResult;
import com.catalogstudio.marketplace.meesho.MeeshoRemoteOrder;
import com.catalogstudio.marketplace.meesho.MeeshoStockUpdate;
import com.catalogstudio.marketplace.service.AmazonCredentialService;
import com.catalogstudio.marketplace.service.AmazonCredentialService.ResolvedCredentials;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Live Amazon SP-API (India / EU endpoint): LWA refresh, orders, listings create/update/delete, shipping labels.
 * Credentials come from {@link AmazonCredentialService} (per-seller connection, else env fallback).
 * Draft SP-API apps still call production endpoints after seller OAuth (version=beta is consent-only).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AmazonSpApiClient {

    public record ListingWriteRequest(
            String sku,
            String title,
            String productType,
            String conditionType,
            Double priceInr,
            int quantity,
            String barcode
    ) {}

    public record ListingWriteResult(boolean ok, int httpStatus, String message, String sku) {}


    private static final String LWA = "https://api.amazon.com/auth/o2/token";
    private static final String SP_API_EU = "https://sellingpartnerapi-eu.amazon.com";
    private static final String SP_API_SANDBOX = "https://sandbox.sellingpartnerapi-eu.amazon.com";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final CatalogStudioProperties properties;
    private final AmazonCredentialService amazonCredentialService;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, CachedToken> tokenCache = new ConcurrentHashMap<>();

    /** True when env OMS flag is on and env LWA triple is present (platform ops path). */
    public boolean configured() {
        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        return cfg.enabled() && cfg.configured();
    }

    public boolean configuredForUser(Long userId) {
        return amazonCredentialService.canResolve(userId);
    }

    public String accessToken(ResolvedCredentials creds) {
        requireCreds(creds);
        CachedToken current = tokenCache.get(creds.cacheKey());
        if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
            return current.token();
        }
        synchronized (this) {
            current = tokenCache.get(creds.cacheKey());
            if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
                return current.token();
            }
            return refresh(creds);
        }
    }

    /** Env-only shortcut for legacy callers. Prefer {@link #fetchOrders(ResolvedCredentials)}. */
    public List<MeeshoRemoteOrder> fetchOrders() {
        return fetchOrders(envCredsOrThrow());
    }

    public List<MeeshoRemoteOrder> fetchOrders(Long userId) {
        return fetchOrders(amazonCredentialService.resolve(userId));
    }

    public List<MeeshoRemoteOrder> fetchOrders(ResolvedCredentials creds) {
        String token = accessToken(creds);
        Instant createdAfter = Instant.now().minus(14, ChronoUnit.DAYS);
        String qs = "MarketplaceIds=" + enc(creds.marketplaceId())
                + "&CreatedAfter=" + enc(createdAfter.toString())
                + "&OrderStatuses=" + enc("Unshipped")
                + "," + enc("PartiallyShipped");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(apiBase(creds) + "/orders/v0/orders?" + qs))
                    .timeout(Duration.ofSeconds(45))
                    .header("x-amz-access-token", token)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Amazon orders HTTP {} body={}", response.statusCode(), truncate(response.body()));
                throw new IllegalStateException("Amazon order pull failed HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
            List<MeeshoRemoteOrder> out = new ArrayList<>();
            for (JsonNode order : root.path("payload").path("Orders")) {
                String orderId = text(order, "AmazonOrderId");
                Double orderTotal = null;
                JsonNode total = order.path("OrderTotal").path("Amount");
                if (total.isNumber()) {
                    orderTotal = total.asDouble();
                } else if (total.isTextual()) {
                    try {
                        orderTotal = Double.parseDouble(total.asText().trim());
                    } catch (Exception ignored) {
                        orderTotal = null;
                    }
                }
                out.add(new MeeshoRemoteOrder(
                        orderId,
                        "",
                        firstNonBlank(text(order, "OrderStatus"), "PENDING"),
                        null,
                        Math.max(1, order.path("NumberOfItemsUnshipped").asInt(1)),
                        text(order.path("BuyerInfo"), "BuyerName"),
                        text(order.path("ShippingAddress"), "City"),
                        null,
                        Instant.now(),
                        orderTotal != null && orderTotal > 0 ? orderTotal : null,
                        objectMapper.convertValue(order, Map.class)));
            }
            log.info("Amazon pulled {} orders (source={})", out.size(), creds.source());
            return out;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Amazon order pull interrupted", ex);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Amazon order pull error: " + ex.getMessage(), ex);
        }
    }

    public int pushStock(List<MeeshoStockUpdate> updates) {
        return pushStock(envCredsOrThrow(), updates);
    }

    public int pushStock(Long userId, List<MeeshoStockUpdate> updates) {
        return pushStock(amazonCredentialService.resolve(userId), updates);
    }

    public int pushStock(ResolvedCredentials creds, List<MeeshoStockUpdate> updates) {
        if (updates == null || updates.isEmpty()) {
            return 0;
        }
        int ok = 0;
        for (MeeshoStockUpdate u : updates) {
            if (!StringUtils.hasText(u.sku())) {
                continue;
            }
            ListingWriteResult result = patchStockAndPrice(creds, u.sku(), Math.max(0, u.availableQty()), null);
            if (result.ok()) {
                ok++;
            }
        }
        return ok;
    }

    /**
     * Create or fully replace a listing (Listings Items PUT).
     * Uses Amazon product type from the request when set; otherwise PRODUCT.
     */
    public ListingWriteResult upsertListing(Long userId, ListingWriteRequest request) {
        return upsertListing(amazonCredentialService.resolve(userId), request);
    }

    public ListingWriteResult upsertListing(ResolvedCredentials creds, ListingWriteRequest request) {
        requireCreds(creds);
        requireSellerId(creds);
        if (request == null || !StringUtils.hasText(request.sku())) {
            return new ListingWriteResult(false, 400, "SKU required", null);
        }
        String sku = request.sku().trim();
        String productType = StringUtils.hasText(request.productType()) ? request.productType().trim() : "PRODUCT";
        String condition = StringUtils.hasText(request.conditionType()) ? request.conditionType().trim() : "new_new";
        String marketplaceId = creds.marketplaceId();
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("productType", productType);
            body.put("requirements", "LISTING");
            ObjectNode attrs = body.putObject("attributes");

            attrs.putArray("condition_type").addObject()
                    .put("value", condition)
                    .put("marketplace_id", marketplaceId);

            if (StringUtils.hasText(request.title())) {
                attrs.putArray("item_name").addObject()
                        .put("value", request.title().trim())
                        .put("marketplace_id", marketplaceId)
                        .put("language_tag", "en_IN");
            }

            if (request.priceInr() != null && request.priceInr() > 0) {
                ObjectNode offer = attrs.putArray("purchasable_offer").addObject();
                offer.put("marketplace_id", marketplaceId);
                offer.put("currency", "INR");
                offer.putArray("our_price").addObject()
                        .putArray("schedule").addObject()
                        .put("value_with_tax", request.priceInr());
            }

            attrs.putArray("fulfillment_availability").addObject()
                    .put("fulfillment_channel_code", "DEFAULT")
                    .put("quantity", Math.max(0, request.quantity()));

            if (StringUtils.hasText(request.barcode())) {
                attrs.putArray("externally_assigned_product_identifier").addObject()
                        .put("type", "ean")
                        .put("value", request.barcode().trim());
            }

            String url = listingsItemUrl(creds, sku);
            HttpRequest http = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(60))
                    .header("x-amz-access-token", accessToken(creds))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> response = HTTP.send(http, HttpResponse.BodyHandlers.ofString());
            boolean ok = response.statusCode() >= 200 && response.statusCode() < 300;
            if (!ok) {
                log.warn("Amazon listing PUT HTTP {} sku={} body={}",
                        response.statusCode(), sku, truncate(response.body()));
            } else {
                log.info("Amazon listing PUT ok sku={} productType={} source={}",
                        sku, productType, creds.source());
            }
            return new ListingWriteResult(
                    ok,
                    response.statusCode(),
                    ok ? "Listing upserted" : truncate(response.body()),
                    sku);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new ListingWriteResult(false, 500, "Interrupted", sku);
        } catch (Exception ex) {
            log.warn("Amazon listing PUT failed sku={}: {}", sku, ex.toString());
            return new ListingWriteResult(false, 500, ex.getMessage(), sku);
        }
    }

    /** Partial update: stock and/or price via Listings Items PATCH. */
    public ListingWriteResult patchStockAndPrice(
            ResolvedCredentials creds, String sku, Integer quantity, Double priceInr) {
        requireCreds(creds);
        requireSellerId(creds);
        if (!StringUtils.hasText(sku)) {
            return new ListingWriteResult(false, 400, "SKU required", null);
        }
        String trimmed = sku.trim();
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("productType", "PRODUCT");
            ObjectNode attrs = body.putObject("attributes");
            if (quantity != null) {
                attrs.putArray("fulfillment_availability").addObject()
                        .put("fulfillment_channel_code", "DEFAULT")
                        .put("quantity", Math.max(0, quantity));
            }
            if (priceInr != null && priceInr > 0) {
                ObjectNode offer = attrs.putArray("purchasable_offer").addObject();
                offer.put("marketplace_id", creds.marketplaceId());
                offer.put("currency", "INR");
                offer.putArray("our_price").addObject()
                        .putArray("schedule").addObject()
                        .put("value_with_tax", priceInr);
            }
            if (attrs.size() == 0) {
                return new ListingWriteResult(false, 400, "Nothing to patch", trimmed);
            }
            HttpRequest http = HttpRequest.newBuilder(URI.create(listingsItemUrl(creds, trimmed)))
                    .timeout(Duration.ofSeconds(45))
                    .header("x-amz-access-token", accessToken(creds))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .method("PATCH", HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> response = HTTP.send(http, HttpResponse.BodyHandlers.ofString());
            boolean ok = response.statusCode() >= 200 && response.statusCode() < 300;
            if (!ok) {
                log.warn("Amazon listing PATCH HTTP {} sku={} body={}",
                        response.statusCode(), trimmed, truncate(response.body()));
            }
            return new ListingWriteResult(
                    ok,
                    response.statusCode(),
                    ok ? "Listing patched" : truncate(response.body()),
                    trimmed);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new ListingWriteResult(false, 500, "Interrupted", trimmed);
        } catch (Exception ex) {
            log.warn("Amazon listing PATCH failed sku={}: {}", trimmed, ex.toString());
            return new ListingWriteResult(false, 500, ex.getMessage(), trimmed);
        }
    }

    public ListingWriteResult deleteListing(Long userId, String sku) {
        return deleteListing(amazonCredentialService.resolve(userId), sku);
    }

    public ListingWriteResult deleteListing(ResolvedCredentials creds, String sku) {
        requireCreds(creds);
        requireSellerId(creds);
        if (!StringUtils.hasText(sku)) {
            return new ListingWriteResult(false, 400, "SKU required", null);
        }
        String trimmed = sku.trim();
        try {
            HttpRequest http = HttpRequest.newBuilder(URI.create(listingsItemUrl(creds, trimmed)))
                    .timeout(Duration.ofSeconds(45))
                    .header("x-amz-access-token", accessToken(creds))
                    .header("Accept", "application/json")
                    .DELETE()
                    .build();
            HttpResponse<String> response = HTTP.send(http, HttpResponse.BodyHandlers.ofString());
            boolean ok = response.statusCode() >= 200 && response.statusCode() < 300;
            if (!ok) {
                log.warn("Amazon listing DELETE HTTP {} sku={} body={}",
                        response.statusCode(), trimmed, truncate(response.body()));
            } else {
                log.info("Amazon listing DELETE ok sku={} source={}", trimmed, creds.source());
            }
            return new ListingWriteResult(
                    ok,
                    response.statusCode(),
                    ok ? "Listing deleted" : truncate(response.body()),
                    trimmed);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new ListingWriteResult(false, 500, "Interrupted", trimmed);
        } catch (Exception ex) {
            log.warn("Amazon listing DELETE failed sku={}: {}", trimmed, ex.toString());
            return new ListingWriteResult(false, 500, ex.getMessage(), trimmed);
        }
    }

    public List<MeeshoLabelResult> fetchLabels(List<String> orderIds) {
        return fetchLabels(envCredsOrNull(), orderIds);
    }

    public List<MeeshoLabelResult> fetchLabels(Long userId, List<String> orderIds) {
        return fetchLabels(amazonCredentialService.resolve(userId), orderIds);
    }

    public List<MeeshoLabelResult> fetchLabels(ResolvedCredentials creds, List<String> orderIds) {
        List<MeeshoLabelResult> results = new ArrayList<>();
        if (orderIds == null) {
            return results;
        }
        for (String orderId : orderIds) {
            results.add(new MeeshoLabelResult(orderId, null, null, "PENDING",
                    "Use Courier integration or Amazon Shipping createShipment for label PDF"
                            + (creds != null && StringUtils.hasText(creds.source())
                                    ? " (creds=" + creds.source() + ")"
                                    : "")));
        }
        return results;
    }

    public boolean updateListingPrice(String sku, double price) {
        return updateListingPrice(envCredsOrNull(), sku, price);
    }

    public boolean updateListingPrice(Long userId, String sku, double price) {
        return updateListingPrice(amazonCredentialService.resolve(userId), sku, price);
    }

    public boolean updateListingPrice(ResolvedCredentials creds, String sku, double price) {
        if (creds == null || !creds.configured() || !StringUtils.hasText(sku)) {
            return false;
        }
        ListingWriteResult result = patchStockAndPrice(creds, sku, null, price);
        return result.ok();
    }

    private static String listingsItemUrl(ResolvedCredentials creds, String sku) {
        return apiBase(creds)
                + "/listings/2021-08-01/items/"
                + enc(creds.sellerId().trim())
                + "/"
                + enc(sku)
                + "?marketplaceIds="
                + enc(creds.marketplaceId());
    }

    private static void requireSellerId(ResolvedCredentials creds) {
        if (!StringUtils.hasText(creds.sellerId())) {
            throw new IllegalStateException(
                    "Amazon Seller ID missing. Save Seller ID on Connect Amazon (Account Info → Merchant token).");
        }
    }

    private ResolvedCredentials envCredsOrThrow() {
        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.configured()) {
            throw new IllegalStateException("Amazon OMS credentials missing in property file");
        }
        return new ResolvedCredentials(
                cfg.clientId().trim(),
                cfg.clientSecret(),
                cfg.refreshToken(),
                StringUtils.hasText(cfg.marketplaceId())
                        ? cfg.marketplaceId().trim()
                        : "A21TJRUUN4KGV",
                StringUtils.hasText(cfg.sellerId()) ? cfg.sellerId().trim() : null,
                cfg.sandbox(),
                "PROPERTY_FILE");
    }

    private ResolvedCredentials envCredsOrNull() {
        CatalogStudioProperties.Oms.Amazon cfg = properties.oms().amazon();
        if (!cfg.configured()) {
            return null;
        }
        return envCredsOrThrow();
    }

    private static void requireCreds(ResolvedCredentials creds) {
        if (creds == null || !creds.configured()) {
            throw new IllegalStateException("Amazon OMS credentials missing");
        }
    }

    private String refresh(ResolvedCredentials creds) {
        try {
            String form = "grant_type=refresh_token"
                    + "&refresh_token=" + enc(creds.refreshToken().trim())
                    + "&client_id=" + enc(creds.clientId().trim())
                    + "&client_secret=" + enc(creds.clientSecret().trim());
            HttpRequest request = HttpRequest.newBuilder(URI.create(LWA))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Amazon LWA HTTP " + response.statusCode() + " " + truncate(response.body()));
            }
            JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
            String token = text(root, "access_token");
            if (!StringUtils.hasText(token)) {
                throw new IllegalStateException("Amazon LWA access_token missing");
            }
            long expiresIn = root.path("expires_in").asLong(3600);
            tokenCache.put(
                    creds.cacheKey(),
                    new CachedToken(token, Instant.now().plusSeconds(Math.max(120, expiresIn - 60))));
            log.info("Amazon LWA token OK (sandbox={} source={})", creds.sandbox(), creds.source());
            return token;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Amazon LWA interrupted", ex);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Amazon LWA error: " + ex.getMessage(), ex);
        }
    }

    private static String apiBase(ResolvedCredentials creds) {
        return creds.sandbox() ? SP_API_SANDBOX : SP_API_EU;
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String value = node.path(field).asText("").trim();
        return value.isEmpty() ? null : value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private static String truncate(String body) {
        if (body == null) {
            return "";
        }
        return body.length() > 400 ? body.substring(0, 400) : body;
    }

    private record CachedToken(String token, Instant expiresAt) {}
}
