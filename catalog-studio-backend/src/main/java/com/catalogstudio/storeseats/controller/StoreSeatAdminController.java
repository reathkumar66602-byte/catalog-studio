package com.catalogstudio.storeseats.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storeseats.service.StoreSeatPaymentService;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/store-seats")
@RequiredArgsConstructor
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
        BigDecimal amount = body == null || body.get("amountInr") == null
                ? null
                : new BigDecimal(String.valueOf(body.get("amountInr")));
        return ApiResponse.ok(
                "Payment link created and emailed",
                paymentService.createPaymentLink(id, SecurityUtils.currentUserId(), amount));
    }
}
