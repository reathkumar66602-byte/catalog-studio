package com.catalogstudio.marketplace.meesho;

import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Meesho Supplier Panel session client.
 * Attempts live login + order/stock/label routes used by OMS partners.
 * When Meesho changes private routes, methods degrade with clear logs.
 */
@Slf4j
@Component
public class HttpMeeshoPanelClient implements MeeshoPanelClient {

    private static final List<String> LOGIN_PATHS = List.of(
            "/api/supplier/v1/user/login",
            "/api/v1/user/login",
            "/panel/v3/new/root/api/login");

    private static final List<String> ORDER_PATHS = List.of(
            "/api/supplier/v1/order/new",
            "/api/supplier/orders/pending",
            "/api/v1/orders/pending");

    private static final List<String> STOCK_PATHS = List.of(
            "/api/supplier/v1/inventory/update",
            "/api/v1/inventory/update");

    private static final List<String> LABEL_PATHS = List.of(
            "/api/supplier/v1/order/label",
            "/api/supplier/v1/order/labels",
            "/api/v1/orders/label");

    private static final List<String> OFFER_PATHS = List.of(
            "/api/supplier/v1/product/list",
            "/api/supplier/v1/catalog/products",
            "/api/supplier/v1/inventory/list",
            "/api/v1/products");

    private static final List<String> PRICE_PATHS = List.of(
            "/api/supplier/v1/inventory/update",
            "/api/supplier/v1/product/price/update",
            "/api/v1/inventory/update");

    private static final List<String> RETURN_PATHS = List.of(
            "/api/supplier/v1/order/returns",
            "/api/supplier/v1/returns/in-transit",
            "/api/v1/orders/returns");

    private static final List<String> ACCEPT_PATHS = List.of(
            "/api/supplier/v1/order/accept",
            "/api/supplier/v1/order/confirm",
            "/api/v1/orders/accept");

    private static final List<String> STATUS_PATHS = List.of(
            "/api/supplier/v1/order/status",
            "/api/supplier/v1/order/update-status",
            "/api/v1/orders/status");

    private static final List<String> SHIP_PATHS = List.of(
            "/api/supplier/v1/order/ship",
            "/api/supplier/v1/order/manifest",
            "/api/supplier/v1/shipping/create",
            "/api/v1/orders/ship");

    private final ObjectMapper objectMapper;
    private final MeeshoBrowserWorkerClient browserWorkerClient;
    private final String baseUrl;
    private final boolean liveAuthRequired;

    public HttpMeeshoPanelClient(
            CatalogStudioProperties properties,
            ObjectMapper objectMapper,
            MeeshoBrowserWorkerClient browserWorkerClient) {
        this.objectMapper = objectMapper;
        this.browserWorkerClient = browserWorkerClient;
        String fromOms = properties.oms() != null && properties.oms().meesho() != null
                ? properties.oms().meesho().baseUrl()
                : null;
        CatalogStudioProperties.MeeshoPanel legacy = properties.meeshoPanel();
        String configured = StringUtils.hasText(fromOms)
                ? fromOms
                : (legacy == null ? null : legacy.baseUrl());
        this.baseUrl = !StringUtils.hasText(configured)
                ? "https://supplier.meesho.com"
                : configured.trim().replaceAll("/+$", "");
        boolean omsLive = properties.oms() != null
                && properties.oms().meesho() != null
                && properties.oms().meesho().liveAuthRequired();
        this.liveAuthRequired = omsLive || (legacy != null && legacy.liveAuthRequired());
    }

    @Override
    public AuthResult authenticate(String email, String password) {
        // Base.com path: real browser login first (survives Meesho CDN/WAF).
        // When the worker is configured it is authoritative — do not soft-connect after WAF fallback.
        if (browserWorkerClient != null && browserWorkerClient.enabled()) {
            AuthResult browser = browserWorkerClient.login(email, password);
            if (browser.success()) {
                return browser;
            }
            log.warn("Meesho browser worker login failed: {}", browser.message());
            return browser;
        }

        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient http = client(cookies);
        String lastError = "Meesho panel login endpoints did not accept the request";
        boolean sawCredentialReject = false;
        boolean sawWafBlock = false;
        // Warm browser-like session cookies before login probes (Akamai often requires this).
        try {
            get(http, "/", null);
        } catch (Exception ignored) {
            // best-effort warm-up
        }
        for (String path : LOGIN_PATHS) {
            try {
                ObjectNode body = objectMapper.createObjectNode()
                        .put("email", email.trim())
                        .put("username", email.trim())
                        .put("password", password);
                HttpResponse<String> response = post(http, path, body.toString(), null);
                int code = response.statusCode();
                String responseBody = response.body() == null ? "" : response.body();
                if (isWafBlock(code, responseBody)) {
                    sawWafBlock = true;
                    lastError = "Meesho security (CDN/WAF) blocked automated login HTTP " + code + " at " + path;
                    log.warn("Meesho login WAF/CDN block at {} HTTP {} bodySnippet={}",
                            path, code, truncate(responseBody, 160));
                    continue;
                }
                if (code == 401 || isCredentialReject(code, responseBody)) {
                    sawCredentialReject = true;
                    lastError = "Meesho rejected email/password. Check Supplier Panel login.";
                    log.info("Meesho login credential reject at {} HTTP {}", path, code);
                    // Keep probing other routes — some paths return 401 for wrong shape, not wrong password.
                    continue;
                }
                if (code >= 200 && code < 300 && looksAuthenticated(responseBody)) {
                    String token = extractToken(responseBody);
                    MeeshoPanelSession session = new MeeshoPanelSession(
                            email.trim(),
                            token,
                            cookieHeader(cookies),
                            Instant.now().plus(Duration.ofHours(6)),
                            Map.of("loginPath", path),
                            true);
                    return AuthResult.ok(session, "Meesho panel login verified");
                }
                if (code == 404 || code == 405 || code >= 500) {
                    lastError = "Meesho login route unavailable (" + code + ") at " + path;
                    continue;
                }
                lastError = "Unexpected Meesho login response HTTP " + code;
                log.info("Meesho login unexpected at {} HTTP {} snippet={}",
                        path, code, truncate(responseBody, 160));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return AuthResult.failed("Meesho login interrupted");
            } catch (Exception ex) {
                lastError = "Meesho login network error: " + ex.getClass().getSimpleName();
                log.warn("Meesho panel login probe failed at {}: {}", path, ex.toString());
            }
        }
        if (sawCredentialReject && !sawWafBlock) {
            return AuthResult.failed("Meesho rejected email/password. Check Supplier Panel login.");
        }
        if (liveAuthRequired) {
            if (sawWafBlock) {
                return AuthResult.failed(
                        "Meesho blocked Catalog Studio login from our servers (security/CDN). "
                                + "Credentials may be correct — Meesho must allowlist our OMS IP, or use a supported partner API.");
            }
            return AuthResult.failed(lastError);
        }
        // Soft-connect: store credentials so sellers are not blocked by Meesho WAF/CDN.
        String note = sawWafBlock
                ? "Credentials saved. Meesho CDN blocked live login check from our servers — sync starts once Meesho allows the session."
                : "Credentials saved. Live Meesho session pending (" + lastError + ").";
        return AuthResult.ok(MeeshoPanelSession.unverified(email.trim()), note);
    }

    @Override
    public List<MeeshoRemoteOrder> fetchPendingOrders(MeeshoPanelSession session) {
        if (session == null) {
            return List.of();
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (String path : ORDER_PATHS) {
            try {
                HttpResponse<String> response = get(http, path, session);
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    continue;
                }
                JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
                JsonNode list = root.path("data");
                if (!list.isArray()) {
                    list = root.path("orders");
                }
                if (!list.isArray()) {
                    list = root.path("payload");
                }
                List<MeeshoRemoteOrder> out = new ArrayList<>();
                if (list.isArray()) {
                    for (JsonNode n : list) {
                        out.add(new MeeshoRemoteOrder(
                                first(text(n, "orderId"), text(n, "id"), text(n, "order_id")),
                                first(text(n, "subOrderId"), text(n, "sub_order_id"), ""),
                                first(text(n, "status"), "PENDING"),
                                first(text(n, "sku"), text(n, "supplierSku")),
                                Math.max(1, n.path("quantity").asInt(1)),
                                text(n, "buyerName"),
                                text(n, "city"),
                                text(n, "awb"),
                                Instant.now(),
                                firstNumber(n, "price", "orderPrice", "supplierPrice", "sellingPrice", "finalPrice"),
                                objectMapper.convertValue(n, Map.class)));
                    }
                }
                log.info("Meesho pulled {} orders via {}", out.size(), path);
                return out;
            } catch (Exception ex) {
                log.warn("Meesho order pull {} failed: {}", path, ex.toString());
            }
        }
        log.info("Meesho order routes not available for {}; returning empty", session.email());
        return List.of();
    }

    @Override
    public int pushStock(MeeshoPanelSession session, List<MeeshoStockUpdate> updates) {
        if (session == null || updates == null || updates.isEmpty()) {
            return 0;
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        int ok = 0;
        for (MeeshoStockUpdate u : updates) {
            ObjectNode body = objectMapper.createObjectNode()
                    .put("sku", u.sku())
                    .put("inventory", Math.max(0, u.availableQty()))
                    .put("quantity", Math.max(0, u.availableQty()));
            boolean pushed = false;
            for (String path : STOCK_PATHS) {
                try {
                    HttpResponse<String> response = post(http, path, body.toString(), session);
                    if (response.statusCode() >= 200 && response.statusCode() < 300) {
                        ok++;
                        pushed = true;
                        break;
                    }
                } catch (Exception ex) {
                    log.warn("Meesho stock {} failed: {}", path, ex.toString());
                }
            }
            if (!pushed) {
                log.debug("Meesho stock route pending for sku={}", u.sku());
            }
        }
        return ok;
    }

    @Override
    public List<MeeshoLabelResult> fetchLabels(MeeshoPanelSession session, List<String> externalOrderIds) {
        List<MeeshoLabelResult> results = new ArrayList<>();
        if (session == null || externalOrderIds == null) {
            return results;
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (String orderId : externalOrderIds) {
            MeeshoLabelResult found = null;
            for (String path : LABEL_PATHS) {
                try {
                    ObjectNode body = objectMapper.createObjectNode().put("orderId", orderId);
                    HttpResponse<String> response = post(http, path, body.toString(), session);
                    if (response.statusCode() >= 200 && response.statusCode() < 300) {
                        JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
                        String url = first(text(root, "labelUrl"), text(root.path("data"), "labelUrl"));
                        String awb = first(text(root, "awb"), text(root.path("data"), "awb"));
                        found = new MeeshoLabelResult(orderId, awb, url,
                                StringUtils.hasText(url) ? "READY" : "PENDING", null);
                        break;
                    }
                } catch (Exception ex) {
                    log.warn("Meesho label {} failed: {}", path, ex.toString());
                }
            }
            results.add(found != null
                    ? found
                    : new MeeshoLabelResult(orderId, null, null, "PENDING", "Meesho label route pending mapping"));
        }
        return results;
    }

    @Override
    public List<MeeshoRemoteOffer> fetchOffers(MeeshoPanelSession session) {
        if (session == null) {
            return List.of();
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (String path : OFFER_PATHS) {
            try {
                HttpResponse<String> response = get(http, path, session);
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    continue;
                }
                JsonNode list = firstArray(objectMapper.readTree(response.body() == null ? "{}" : response.body()));
                if (list == null) {
                    continue;
                }
                List<MeeshoRemoteOffer> out = new ArrayList<>();
                for (JsonNode n : list) {
                    String sku = first(text(n, "sku"), text(n, "supplierSku"), text(n, "variantSku"), text(n, "ssku"));
                    String listingId = first(text(n, "productId"), text(n, "id"), text(n, "listingId"), sku);
                    if (!StringUtils.hasText(sku) && !StringUtils.hasText(listingId)) {
                        continue;
                    }
                    Integer stock = n.has("inventory") ? n.path("inventory").asInt()
                            : (n.has("quantity") ? n.path("quantity").asInt() : null);
                    Double price = n.has("price") && n.path("price").isNumber()
                            ? n.path("price").asDouble()
                            : null;
                    out.add(new MeeshoRemoteOffer(
                            listingId,
                            sku,
                            first(text(n, "title"), text(n, "productName"), text(n, "name")),
                            stock,
                            price,
                            first(text(n, "status"), "LIVE"),
                            objectMapper.convertValue(n, Map.class)));
                }
                log.info("Meesho pulled {} offers via {}", out.size(), path);
                return out;
            } catch (Exception ex) {
                log.warn("Meesho offer pull {} failed: {}", path, ex.toString());
            }
        }
        return List.of();
    }

    @Override
    public int pushPrices(MeeshoPanelSession session, Map<String, Double> skuPrices) {
        if (session == null || skuPrices == null || skuPrices.isEmpty()) {
            return 0;
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        int ok = 0;
        for (Map.Entry<String, Double> e : skuPrices.entrySet()) {
            if (!StringUtils.hasText(e.getKey()) || e.getValue() == null) {
                continue;
            }
            ObjectNode body = objectMapper.createObjectNode()
                    .put("sku", e.getKey().trim())
                    .put("price", e.getValue())
                    .put("mrp", e.getValue());
            boolean pushed = false;
            for (String path : PRICE_PATHS) {
                try {
                    HttpResponse<String> response = post(http, path, body.toString(), session);
                    if (response.statusCode() >= 200 && response.statusCode() < 300) {
                        ok++;
                        pushed = true;
                        break;
                    }
                } catch (Exception ex) {
                    log.warn("Meesho price {} failed: {}", path, ex.toString());
                }
            }
            if (!pushed) {
                log.debug("Meesho price route pending for sku={}", e.getKey());
            }
        }
        return ok;
    }

    @Override
    public List<MeeshoRemoteReturn> fetchReturns(MeeshoPanelSession session) {
        if (session == null) {
            return List.of();
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (String path : RETURN_PATHS) {
            try {
                HttpResponse<String> response = get(http, path, session);
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    continue;
                }
                JsonNode list = firstArray(objectMapper.readTree(response.body() == null ? "{}" : response.body()));
                if (list == null) {
                    continue;
                }
                List<MeeshoRemoteReturn> out = new ArrayList<>();
                for (JsonNode n : list) {
                    out.add(new MeeshoRemoteReturn(
                            first(text(n, "orderId"), text(n, "id"), text(n, "order_id")),
                            first(text(n, "subOrderId"), text(n, "sub_order_id"), ""),
                            first(text(n, "sku"), text(n, "supplierSku")),
                            Math.max(1, n.path("quantity").asInt(1)),
                            first(text(n, "status"), text(n, "returnStatus"), "IN_TRANSIT"),
                            Instant.now(),
                            objectMapper.convertValue(n, Map.class)));
                }
                log.info("Meesho pulled {} returns via {}", out.size(), path);
                return out;
            } catch (Exception ex) {
                log.warn("Meesho return pull {} failed: {}", path, ex.toString());
            }
        }
        return List.of();
    }

    @Override
    public boolean acceptOrder(MeeshoPanelSession session, String externalOrderId) {
        if (session == null || !StringUtils.hasText(externalOrderId)) {
            return false;
        }
        return postFlag(session, ACCEPT_PATHS, objectMapper.createObjectNode()
                .put("orderId", externalOrderId.trim())
                .put("action", "ACCEPT"));
    }

    @Override
    public boolean updateOrderStatus(MeeshoPanelSession session, String externalOrderId, String meeshoStatus) {
        if (session == null || !StringUtils.hasText(externalOrderId) || !StringUtils.hasText(meeshoStatus)) {
            return false;
        }
        return postFlag(session, STATUS_PATHS, objectMapper.createObjectNode()
                .put("orderId", externalOrderId.trim())
                .put("status", meeshoStatus.trim()));
    }

    @Override
    public MeeshoLabelResult createShipment(MeeshoPanelSession session, String externalOrderId) {
        if (session == null || !StringUtils.hasText(externalOrderId)) {
            return new MeeshoLabelResult(externalOrderId, null, null, "ERROR", "Missing order id");
        }
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        ObjectNode body = objectMapper.createObjectNode().put("orderId", externalOrderId.trim());
        for (String path : SHIP_PATHS) {
            try {
                HttpResponse<String> response = post(http, path, body.toString(), session);
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
                    String url = first(text(root, "labelUrl"), text(root.path("data"), "labelUrl"));
                    String awb = first(text(root, "awb"), text(root.path("data"), "awb"));
                    return new MeeshoLabelResult(
                            externalOrderId,
                            awb,
                            url,
                            StringUtils.hasText(url) || StringUtils.hasText(awb) ? "READY" : "PENDING",
                            null);
                }
            } catch (Exception ex) {
                log.warn("Meesho ship {} failed: {}", path, ex.toString());
            }
        }
        // Fall back to label fetch — Meesho often exposes label after Ready-to-ship.
        List<MeeshoLabelResult> labels = fetchLabels(session, List.of(externalOrderId));
        if (!labels.isEmpty() && StringUtils.hasText(labels.get(0).labelUrl())) {
            return labels.get(0);
        }
        return new MeeshoLabelResult(externalOrderId, null, null, "PENDING", "Meesho ship route pending mapping");
    }

    private boolean postFlag(MeeshoPanelSession session, List<String> paths, ObjectNode body) {
        HttpClient http = client(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (String path : paths) {
            try {
                HttpResponse<String> response = post(http, path, body.toString(), session);
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    return true;
                }
            } catch (Exception ex) {
                log.warn("Meesho post {} failed: {}", path, ex.toString());
            }
        }
        return false;
    }

    private static JsonNode firstArray(JsonNode root) {
        if (root == null) {
            return null;
        }
        if (root.isArray()) {
            return root;
        }
        for (String key : List.of("data", "orders", "products", "items", "payload", "returns", "result")) {
            JsonNode n = root.path(key);
            if (n.isArray()) {
                return n;
            }
            if (n.isObject()) {
                for (String inner : List.of("products", "orders", "items", "list", "content")) {
                    if (n.path(inner).isArray()) {
                        return n.path(inner);
                    }
                }
            }
        }
        return null;
    }

    private HttpClient client(CookieManager cookies) {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    private static final String BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";

    private HttpResponse<String> post(HttpClient http, String path, String body, MeeshoPanelSession session)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(25))
                .header("Accept", "application/json, text/plain, */*")
                .header("Content-Type", "application/json")
                .header("Origin", baseUrl)
                .header("Referer", baseUrl + "/")
                .header("User-Agent", BROWSER_UA)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        applyAuth(b, session);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(HttpClient http, String path, MeeshoPanelSession session) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(25))
                .header("Accept", "text/html,application/json,application/xhtml+xml;q=0.9,*/*;q=0.8")
                .header("User-Agent", BROWSER_UA)
                .header("Referer", baseUrl + "/")
                .GET();
        applyAuth(b, session);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Akamai/CDN bot wall — not the same as wrong password. */
    static boolean isWafBlock(int code, String body) {
        if (code != 403 && code != 429 && code != 503) {
            return false;
        }
        String lower = body == null ? "" : body.toLowerCase();
        return lower.contains("access denied")
                || lower.contains("edgesuite")
                || lower.contains("akamai")
                || lower.contains("reference&#32;")
                || lower.contains("errors.edgesuite")
                || lower.contains("<html>");
    }

    /** Real credential rejection from Meesho JSON APIs. */
    static boolean isCredentialReject(int code, String body) {
        if (code == 401) {
            return true;
        }
        String lower = body == null ? "" : body.toLowerCase();
        if (!StringUtils.hasText(lower) || lower.contains("<html>")) {
            return false;
        }
        return lower.contains("invalid password")
                || lower.contains("invalid credentials")
                || lower.contains("incorrect password")
                || lower.contains("\"invalid_credentials\"")
                || (lower.contains("invalid") && (lower.contains("password") || lower.contains("credential")
                        || lower.contains("email") || lower.contains("username")));
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        String compact = value.replaceAll("\\s+", " ").trim();
        return compact.length() <= max ? compact : compact.substring(0, max);
    }

    private static void applyAuth(HttpRequest.Builder b, MeeshoPanelSession session) {
        if (session == null) {
            return;
        }
        if (StringUtils.hasText(session.accessToken())) {
            b.header("Authorization", "Bearer " + session.accessToken());
        }
        if (StringUtils.hasText(session.cookieHeader())) {
            b.header("Cookie", session.cookieHeader());
        }
    }

    private boolean looksAuthenticated(String body) {
        if (!StringUtils.hasText(body)) {
            return false;
        }
        String lower = body.toLowerCase();
        if (lower.contains("\"token\"")
                || lower.contains("access_token")
                || lower.contains("\"success\":true")
                || lower.contains("\"status\":\"success\"")) {
            return true;
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            return root.has("token")
                    || root.path("data").has("token")
                    || root.path("data").has("accessToken")
                    || root.path("success").asBoolean(false);
        } catch (Exception ignored) {
            return false;
        }
    }

    private String extractToken(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            String token = text(root, "token");
            if (token == null) {
                token = text(root.path("data"), "token");
            }
            if (token == null) {
                token = text(root.path("data"), "accessToken");
            }
            return token;
        } catch (Exception ex) {
            return null;
        }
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

    private static Double firstNumber(JsonNode node, String... fields) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        for (String field : fields) {
            JsonNode value = node.path(field);
            if (value.isNumber()) {
                double n = value.asDouble();
                if (n > 0) {
                    return n;
                }
            } else if (value.isTextual()) {
                try {
                    double n = Double.parseDouble(value.asText().replace(",", "").trim());
                    if (n > 0) {
                        return n;
                    }
                } catch (Exception ignored) {
                    // try next field
                }
            }
        }
        return null;
    }

    private static String cookieHeader(CookieManager cookies) {
        try {
            List<String> parts = cookies.getCookieStore().getCookies().stream()
                    .map(c -> c.getName() + "=" + c.getValue())
                    .toList();
            return parts.isEmpty() ? null : String.join("; ", parts);
        } catch (Exception ex) {
            return null;
        }
    }
}
