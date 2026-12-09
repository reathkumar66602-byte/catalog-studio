package com.catalogstudio.supplier.client;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.config.SupplierProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
public class HttpPlatformCouponClient implements PlatformCouponClient {

    private final SupplierProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public HttpPlatformCouponClient(SupplierProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public CouponConfig fetchConfig() {
        try {
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/internal/v1/coupons/config"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json")
                    .header("X-Internal-Api-Key", properties.platform().internalApiKey())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                return CouponConfig.allEnabled();
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.path("data");
            if (data.isMissingNode() || data.isNull()) {
                return CouponConfig.allEnabled();
            }
            return new CouponConfig(
                    data.path("referralProgramEnabled").asBoolean(true),
                    data.path("signupCouponEnabled").asBoolean(true),
                    data.path("checkoutCouponsEnabled").asBoolean(true),
                    data.path("landingDiscountsEnabled").asBoolean(true)
            );
        } catch (Exception ex) {
            log.warn("Could not fetch platform coupon config (defaulting to enabled): {}", ex.toString());
            return CouponConfig.allEnabled();
        }
    }

    @Override
    public RewardCouponDiscount previewRewardCoupon(Long userId, String code, BigDecimal subtotal, String orderRef) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("code", code);
        body.put("subtotal", subtotal);
        body.put("orderRef", orderRef);
        return postForDiscount("/internal/v1/coupons/reward/preview", body);
    }

    @Override
    public RewardCouponDiscount redeemRewardCoupon(Long userId, String code, BigDecimal subtotal, String reference) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("code", code);
        body.put("subtotal", subtotal);
        body.put("paymentType", "WHOLESALE_ORDER");
        body.put("reference", reference);
        return postForDiscount("/internal/v1/coupons/reward/redeem", body);
    }

    private RewardCouponDiscount postForDiscount(String path, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("X-Internal-Api-Key", properties.platform().internalApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw statusException(response.statusCode(), response.body());
            }
            JsonNode data = objectMapper.readTree(response.body()).path("data");
            return new RewardCouponDiscount(
                    data.path("code").asText(),
                    data.path("discountType").asText(),
                    data.path("discountValue").decimalValue(),
                    data.path("discountAmount").decimalValue(),
                    data.path("label").asText("")
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Platform reward coupon call {} failed: {}", path, ex.toString());
            throw ApiException.unavailable("Could not validate reward coupon right now");
        }
    }

    private String baseUrl() {
        return properties.platform().baseUrl().replaceAll("/$", "");
    }

    private ApiException statusException(int status, String body) {
        String message = "Invalid coupon code";
        try {
            ApiResponse<?> parsed = objectMapper.readValue(body, ApiResponse.class);
            if (parsed.message() != null && !parsed.message().isBlank()) {
                message = parsed.message();
            }
        } catch (Exception ignored) {
            // keep default
        }
        if (status >= 500) {
            return ApiException.unavailable(message);
        }
        return ApiException.badRequest(message);
    }
}
