package com.catalogstudio.storeseats.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storeseats.service.StoreSeatPaymentService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/store-seats/addon")
@RequiredArgsConstructor
public class StoreSeatAddonController {

    private final StoreSeatPaymentService paymentService;

    @GetMapping
    public ApiResponse<Map<String, Object>> offer() {
        return ApiResponse.ok(paymentService.addonOffer(SecurityUtils.currentUserId()));
    }

    @PostMapping("/checkout")
    public ApiResponse<Map<String, Object>> checkout() {
        return ApiResponse.ok(
                "Add-on checkout started",
                paymentService.checkoutAddon(SecurityUtils.currentUserId()));
    }
}
