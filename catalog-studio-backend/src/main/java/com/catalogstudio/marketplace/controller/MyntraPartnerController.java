package com.catalogstudio.marketplace.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.marketplace.dto.MyntraPartnerConnectRequest;
import com.catalogstudio.marketplace.dto.SellerConnectionResponse;
import com.catalogstudio.marketplace.service.MyntraPartnerConnectionService;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/marketplaces/myntra/partner-api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPERADMIN', 'ADMIN', 'SELLER')")
@Tag(name = "Myntra Partner API")
public class MyntraPartnerController {

    private final MyntraPartnerConnectionService myntraPartnerConnectionService;

    @GetMapping
    public ApiResponse<SellerConnectionResponse> status() {
        return ApiResponse.ok(myntraPartnerConnectionService.status(SecurityUtils.currentUserId()));
    }

    @PostMapping("/connect")
    public ApiResponse<SellerConnectionResponse> connect(@Valid @RequestBody MyntraPartnerConnectRequest request) {
        return ApiResponse.ok(
                "Myntra PPMP credentials saved",
                myntraPartnerConnectionService.connect(SecurityUtils.currentUserId(), request));
    }

    @DeleteMapping
    public ApiResponse<SellerConnectionResponse> disconnect() {
        return ApiResponse.ok(
                "Myntra PPMP disconnected",
                myntraPartnerConnectionService.disconnect(SecurityUtils.currentUserId()));
    }
}
