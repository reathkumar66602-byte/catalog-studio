package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.config.SupplierProperties;
import com.catalogstudio.wholesale.dto.StoreSeatRequestResponse;
import com.catalogstudio.wholesale.service.WholesaleStoreSeatService;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/store-seats")
@RequiredArgsConstructor
public class WholesaleInternalSeatController {

    private final SupplierProperties properties;
    private final WholesaleStoreSeatService seatService;

    @GetMapping("/owners/{ownerUserId}/quota")
    public ApiResponse<com.catalogstudio.wholesale.dto.StoreSeatQuotaResponse> ownerQuota(
            @PathVariable Long ownerUserId,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        return ApiResponse.ok(seatService.quotaForOwnerUserId(ownerUserId));
    }

    @PostMapping("/owners/{ownerUserId}/grant")
    public ApiResponse<com.catalogstudio.wholesale.dto.StoreSeatQuotaResponse> grantAddon(
            @PathVariable Long ownerUserId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        int extraSeats = 0;
        if (body != null && body.get("extraSeats") instanceof Number number) {
            extraSeats = number.intValue();
        } else if (body != null && body.get("extraSeats") != null) {
            extraSeats = Integer.parseInt(String.valueOf(body.get("extraSeats")));
        }
        String orderId = body == null || body.get("orderId") == null ? null : String.valueOf(body.get("orderId"));
        return ApiResponse.ok(seatService.grantPaidAddon(ownerUserId, extraSeats, orderId));
    }

    @GetMapping("/requests/{id}")
    public ApiResponse<StoreSeatRequestResponse> get(@PathVariable UUID id, HttpServletRequest request) {
        requireInternalKey(request);
        return ApiResponse.ok(seatService.getRequest(id));
    }

    @PostMapping("/requests/{id}/contacted")
    public ApiResponse<StoreSeatRequestResponse> contacted(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        Long adminId = longVal(body, "adminUserId");
        String note = body == null || body.get("adminNote") == null ? null : String.valueOf(body.get("adminNote"));
        return ApiResponse.ok(seatService.markContacted(id, adminId, note));
    }

    @PostMapping("/requests/{id}/payment-sent")
    public ApiResponse<StoreSeatRequestResponse> paymentSent(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        BigDecimal amount = new BigDecimal(String.valueOf(body.get("amountInr")));
        String orderId = String.valueOf(body.get("orderId"));
        Instant expiresAt = Instant.parse(String.valueOf(body.get("expiresAt")));
        Long adminId = longVal(body, "adminUserId");
        return ApiResponse.ok(seatService.markPaymentSent(id, adminId, amount, orderId, expiresAt));
    }

    @PostMapping("/requests/{id}/paid")
    public ApiResponse<StoreSeatRequestResponse> paid(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        String orderId = body == null || body.get("orderId") == null ? null : String.valueOf(body.get("orderId"));
        return ApiResponse.ok(seatService.markPaid(id, orderId));
    }

    @PostMapping("/requests/{id}/fulfill")
    public ApiResponse<StoreSeatRequestResponse> fulfill(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        String orderId = body == null || body.get("orderId") == null ? null : String.valueOf(body.get("orderId"));
        return ApiResponse.ok(seatService.fulfillPaid(id, orderId));
    }

    @PostMapping("/requests/{id}/reject")
    public ApiResponse<StoreSeatRequestResponse> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        requireInternalKey(request);
        Long adminId = longVal(body, "adminUserId");
        String note = body == null || body.get("adminNote") == null ? null : String.valueOf(body.get("adminNote"));
        return ApiResponse.ok(seatService.reject(id, adminId, note));
    }

    private void requireInternalKey(HttpServletRequest request) {
        String expected = properties.platform().internalApiKey();
        String provided = request.getHeader("X-Internal-Api-Key");
        if (!StringUtils.hasText(expected) || !StringUtils.hasText(provided)
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        provided.getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.unauthorized("Invalid internal API key");
        }
    }

    private static Long longVal(Map<String, Object> body, String key) {
        if (body == null || body.get(key) == null) {
            return null;
        }
        Object value = body.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
