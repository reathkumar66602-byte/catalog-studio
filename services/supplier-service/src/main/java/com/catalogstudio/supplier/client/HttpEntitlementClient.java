package com.catalogstudio.supplier.client;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.config.SupplierProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class HttpEntitlementClient implements EntitlementClient {

    private static final long CACHE_TTL_MS = 60_000L;

    private final SupplierProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final ConcurrentHashMap<Long, CacheEntry> cache = new ConcurrentHashMap<>();

    public HttpEntitlementClient(SupplierProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public EntitlementSnapshot accessOf(Long userId) {
        if (userId == null) {
            return emptySnapshot();
        }
        CacheEntry cached = cache.get(userId);
        long now = System.currentTimeMillis();
        if (cached != null && cached.expiresAtMs() > now) {
            return cached.snapshot();
        }
        EntitlementSnapshot fresh = fetch(userId);
        cache.put(userId, new CacheEntry(fresh, now + CACHE_TTL_MS));
        return fresh;
    }

    private EntitlementSnapshot fetch(Long userId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.platform().baseUrl().replaceAll("/$", "")
                            + "/internal/v1/billing/users/" + userId + "/access"))
                    .timeout(Duration.ofSeconds(3))
                    .header("X-Internal-Api-Key", properties.platform().internalApiKey())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw ApiException.unavailable("Billing entitlement service unavailable");
            }
            ApiResponse<EntitlementSnapshot> body = objectMapper.readValue(
                    response.body(), new TypeReference<ApiResponse<EntitlementSnapshot>>() {});
            if (body.data() == null) {
                return emptySnapshot();
            }
            return body.data();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Entitlement lookup failed for {}: {}", userId, ex.toString());
            throw ApiException.unavailable("Billing entitlement service unavailable");
        }
    }

    private static EntitlementSnapshot emptySnapshot() {
        return new EntitlementSnapshot(null, false, Map.of(), false, false);
    }

    private record CacheEntry(EntitlementSnapshot snapshot, long expiresAtMs) {}
}
