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
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class HttpStoreStaffInviteClient implements StoreStaffInviteClient {

    private final SupplierProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public HttpStoreStaffInviteClient(SupplierProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public InviteResult invite(String email, String storeName, String roleLabel, String invitedByName) {
        try {
            Map<String, String> body = new LinkedHashMap<>();
            body.put("email", email);
            body.put("storeName", storeName);
            body.put("roleLabel", roleLabel);
            body.put("invitedByName", invitedByName == null ? "Store owner" : invitedByName);
            String json = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.platform().baseUrl().replaceAll("/$", "")
                            + "/internal/v1/users/store-staff-invite"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Api-Key", properties.platform().internalApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                log.warn("Store staff invite failed HTTP {}: {}", response.statusCode(), response.body());
                throw ApiException.badRequest(extractMessage(response.body(), "Could not invite store user"));
            }
            ApiResponse<Map<String, Object>> parsed = objectMapper.readValue(
                    response.body(), new TypeReference<ApiResponse<Map<String, Object>>>() {});
            Map<String, Object> data = parsed.data() == null ? Map.of() : parsed.data();
            Number id = (Number) data.get("userId");
            if (id == null) {
                throw ApiException.unavailable("Invite succeeded but platform returned no user id");
            }
            return new InviteResult(
                    id.longValue(),
                    String.valueOf(data.getOrDefault("email", email)),
                    String.valueOf(data.getOrDefault("name", email)),
                    Boolean.TRUE.equals(data.get("created")));
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Store staff invite failed: {}", ex.toString());
            throw ApiException.unavailable("Could not invite store user via identity platform");
        }
    }

    private String extractMessage(String body, String fallback) {
        try {
            ApiResponse<Object> parsed = objectMapper.readValue(body, new TypeReference<ApiResponse<Object>>() {});
            if (parsed.message() != null && !parsed.message().isBlank()) {
                return parsed.message();
            }
        } catch (Exception ignored) {
            // fall through
        }
        return fallback;
    }
}
