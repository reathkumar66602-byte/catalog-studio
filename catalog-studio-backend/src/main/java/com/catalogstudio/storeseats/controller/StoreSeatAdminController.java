package com.catalogstudio.storeseats.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storeseats.dto.SeatPaymentLinkRequest;
import com.catalogstudio.storeseats.service.StoreSeatPaymentService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/store-seats")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class StoreSeatAdminController {

    private final StoreSeatPaymentService paymentService;

    @PostMapping("/requests/{id}/contact")
    public ApiResponse<Map<String, Object>> contact(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String message = body == null ? null : body.get("message");
        return ApiResponse.ok("Store contacted by email", paymentService.contactStore(id, SecurityUtils.currentUserId(), message));
    }

    @PostMapping("/requests/{id}/payment-link")
    public ApiResponse<Map<String, Object>> paymentLink(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body
    ) {
        return ApiResponse.ok(
                "Payment link created and emailed",
                paymentService.createPaymentLink(id, SecurityUtils.currentUserId(), toQuote(body)));
    }

    @PostMapping("/requests/{id}/apply-seats")
    public ApiResponse<Map<String, Object>> applySeats(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Extra staff seats applied to the store",
                paymentService.applySeats(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/requests/{id}/reject")
    public ApiResponse<Map<String, Object>> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String note = body == null ? null : body.get("adminNote");
        return ApiResponse.ok(
                "Seat request rejected",
                paymentService.rejectRequest(id, SecurityUtils.currentUserId(), note));
    }

    @PostMapping("/payments/{orderId}/refresh")
    public ApiResponse<Map<String, Object>> refresh(@PathVariable String orderId) {
        return ApiResponse.ok(paymentService.refreshStatus(orderId, SecurityUtils.currentUserId(), true));
    }

    private static SeatPaymentLinkRequest toQuote(Map<String, Object> body) {
        if (body == null) {
            return new SeatPaymentLinkRequest(null, null, null, true, true, List.of());
        }
        BigDecimal amount = body.get("amountInr") == null ? null : new BigDecimal(String.valueOf(body.get("amountInr")));
        Integer expiryHours = null;
        if (body.get("expiryHours") != null && !String.valueOf(body.get("expiryHours")).isBlank()) {
            expiryHours = Integer.valueOf(String.valueOf(body.get("expiryHours")));
        }
        Boolean sendOwner = body.get("sendToOwnerEmail") == null ? null : Boolean.valueOf(String.valueOf(body.get("sendToOwnerEmail")));
        Boolean sendStore = body.get("sendToStoreEmail") == null ? null : Boolean.valueOf(String.valueOf(body.get("sendToStoreEmail")));
        List<String> extra = List.of();
        Object extraRaw = body.get("extraEmails");
        if (extraRaw instanceof List<?> list) {
            extra = list.stream().map(String::valueOf).toList();
        } else if (extraRaw != null && !String.valueOf(extraRaw).isBlank()) {
            extra = List.of(String.valueOf(extraRaw).split("[,;\\s]+"));
        }
        String description = body.get("mailDescription") == null ? null : String.valueOf(body.get("mailDescription"));
        return new SeatPaymentLinkRequest(amount, description, expiryHours, sendOwner, sendStore, extra);
    }
}
