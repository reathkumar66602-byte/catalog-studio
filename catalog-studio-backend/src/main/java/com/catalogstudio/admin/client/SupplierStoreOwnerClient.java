package com.catalogstudio.admin.client;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SupplierStoreOwnerClient {

    private static final long CACHE_TTL_MS = 60_000L;

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;
    private final String supplierBaseUrl;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    private volatile CacheEntry cache;

    public SupplierStoreOwnerClient(
            CatalogStudioProperties properties,
            ObjectMapper objectMapper,
            @Value("${catalogstudio.monitoring.supplier-health-url:http://localhost:8081/actuator/health}") String healthUrl
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.supplierBaseUrl = healthUrl.replace("/actuator/health", "");
    }

    public Set<Long> ownerUserIds() {
        CacheEntry cached = cache;
        long now = System.currentTimeMillis();
        if (cached != null && cached.expiresAtMs() > now) {
            return cached.ids();
        }
        Set<Long> fresh = fetch();
        cache = new CacheEntry(fresh, now + CACHE_TTL_MS);
        return fresh;
    }

    private Set<Long> fetch() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(supplierBaseUrl.replaceAll("/$", "") + "/internal/v1/stores/owner-ids"))
                    .timeout(Duration.ofSeconds(5))
                    .header("X-Internal-Api-Key", properties.modules().internalApiKey())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                log.warn("Supplier store owner lookup -> {}", response.statusCode());
                throw new IllegalStateException("Supplier store owner lookup failed");
            }
            ApiResponse<List<Long>> body = objectMapper.readValue(response.body(), new TypeReference<>() {});
            if (body.data() == null) {
                return Set.of();
            }
            return Set.copyOf(new HashSet<>(body.data()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Supplier store owner lookup interrupted", ex);
        } catch (Exception ex) {
            log.warn("Supplier store owner lookup failed: {}", ex.toString());
            throw new IllegalStateException("Could not reach supplier store service", ex);
        }
    }

    private record CacheEntry(Set<Long> ids, long expiresAtMs) {}
}
