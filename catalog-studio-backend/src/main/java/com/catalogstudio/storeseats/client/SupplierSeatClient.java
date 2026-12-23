package com.catalogstudio.storeseats.client;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SupplierSeatClient {

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;
    private final String supplierBaseUrl;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public SupplierSeatClient(
            CatalogStudioProperties properties,
            ObjectMapper objectMapper,
            @Value("${catalogstudio.monitoring.supplier-health-url:http://localhost:8081/actuator/health}") String healthUrl
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.supplierBaseUrl = healthUrl.replace("/actuator/health", "");
    }

    public SeatRequestSnapshot getRequest(UUID requestId) {
        return read(send("GET", "/internal/v1/store-seats/requests/" + requestId, null));
    }

    public java.util.Optional<StoreQuotaSnapshot> findOwnerQuota(Long ownerUserId) {
        try {
            return java.util.Optional.of(readQuota(send("GET", "/internal/v1/store-seats/owners/" + ownerUserId + "/quota", null)));
        } catch (ApiException ex) {
            if (ex.getStatus() == org.springframework.http.HttpStatus.NOT_FOUND) {
                return java.util.Optional.empty();
            }
            throw ex;
        }
    }

    public StoreQuotaSnapshot grantAddon(Long ownerUserId, int extraSeats, String orderId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("extraSeats", extraSeats);
        body.put("orderId", orderId);
        return readQuota(send("POST", "/internal/v1/store-seats/owners/" + ownerUserId + "/grant", body));
    }

    public SeatRequestSnapshot markContacted(UUID requestId, Long adminUserId, String adminNote) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("adminUserId", adminUserId);
        body.put("adminNote", adminNote);
        return read(send("POST", "/internal/v1/store-seats/requests/" + requestId + "/contacted", body));
    }

    public SeatRequestSnapshot markPaymentSent(
            UUID requestId, Long adminUserId, BigDecimal amountInr, String orderId, Instant expiresAt
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("adminUserId", adminUserId);
        body.put("amountInr", amountInr);
        body.put("orderId", orderId);
        body.put("expiresAt", expiresAt.toString());
        return read(send("POST", "/internal/v1/store-seats/requests/" + requestId + "/payment-sent", body));
    }

    public SeatRequestSnapshot markPaid(UUID requestId, String orderId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderId", orderId);
        return read(send("POST", "/internal/v1/store-seats/requests/" + requestId + "/paid", body));
    }

    public SeatRequestSnapshot fulfill(UUID requestId, String orderId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderId", orderId);
        return read(send("POST", "/internal/v1/store-seats/requests/" + requestId + "/fulfill", body));
    }

    public SeatRequestSnapshot reject(UUID requestId, Long adminUserId, String adminNote) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("adminUserId", adminUserId);
        body.put("adminNote", adminNote);
        return read(send("POST", "/internal/v1/store-seats/requests/" + requestId + "/reject", body));
    }

    private String send(String method, String path, Map<String, Object> body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(supplierBaseUrl.replaceAll("/$", "") + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("X-Internal-Api-Key", properties.modules().internalApiKey())
                    .header("Content-Type", "application/json");
            if ("GET".equals(method)) {
                builder.GET();
            } else {
                builder.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body == null ? Map.of() : body)));
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) {
                throw ApiException.notFound(extractMessage(response.body(), "Store not found"));
            }
            if (response.statusCode() >= 400) {
                log.warn("Supplier seat API {} {} -> {}", method, path, response.statusCode());
                throw ApiException.badRequest(extractMessage(response.body(), "Supplier seat service rejected the request"));
            }
            return response.body();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Supplier seat API failed: {}", ex.toString());
            throw ApiException.unavailable("Could not reach supplier store service");
        }
    }

    private SeatRequestSnapshot read(String json) {
        try {
            ApiResponse<SeatRequestSnapshot> parsed = objectMapper.readValue(json, new TypeReference<>() {});
            if (parsed.data() == null) {
                throw ApiException.unavailable("Supplier seat service returned no data");
            }
            return parsed.data();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.unavailable("Could not read supplier seat response");
        }
    }

    private StoreQuotaSnapshot readQuota(String json) {
        try {
            ApiResponse<StoreQuotaSnapshot> parsed = objectMapper.readValue(json, new TypeReference<>() {});
            if (parsed.data() == null) {
                throw ApiException.unavailable("Supplier seat service returned no data");
            }
            return parsed.data();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.unavailable("Could not read supplier seat response");
        }
    }

    private String extractMessage(String body, String fallback) {
        try {
            ApiResponse<Object> parsed = objectMapper.readValue(body, new TypeReference<>() {});
            if (parsed.message() != null && !parsed.message().isBlank()) {
                return parsed.message();
            }
        } catch (Exception ignored) {
            /* use fallback */
        }
        return fallback;
    }

    public record SeatRequestSnapshot(
            UUID id,
            long storeNumber,
            String storeName,
            String storeEmail,
            Long ownerUserId,
            String ownerEmail,
            int extraSeats,
            String note,
            String status,
            String adminNote,
            BigDecimal amountInr,
            String paymentOrderId,
            Instant paymentExpiresAt,
            Instant contactedAt,
            Instant paidAt,
            Instant fulfilledAt,
            Instant createdAt
    ) {}

    public record StoreQuotaSnapshot(
            long storeNumber,
            String storeName,
            String storeEmail,
            int staffSeatLimit,
            long staffUsed,
            int staffRemaining,
            SeatRequestSnapshot openRequest
    ) {}
}
