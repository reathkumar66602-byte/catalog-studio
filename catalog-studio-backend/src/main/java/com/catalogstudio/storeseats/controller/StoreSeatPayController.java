package com.catalogstudio.storeseats.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storeseats.service.StoreSeatPaymentService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/store-seats/payments")
@RequiredArgsConstructor
public class StoreSeatPayController {

    private final StoreSeatPaymentService paymentService;

    @GetMapping("/{orderId}")
    public ApiResponse<Map<String, Object>> view(@PathVariable String orderId) {
        return ApiResponse.ok(paymentService.paymentView(orderId, SecurityUtils.currentUserId(), false));
    }

    @PostMapping("/{orderId}/checkout")
    public ApiResponse<Map<String, Object>> checkout(
            @PathVariable String orderId,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String phone = body == null ? null : body.get("customerPhone");
        String couponCode = body == null ? null : body.get("couponCode");
        return ApiResponse.ok(paymentService.startCheckout(orderId, SecurityUtils.currentUserId(), phone, couponCode));
    }

    @PostMapping("/{orderId}/refresh")
    public ApiResponse<Map<String, Object>> refresh(@PathVariable String orderId) {
        return ApiResponse.ok(paymentService.refreshStatus(orderId, SecurityUtils.currentUserId(), false));
    }
}
