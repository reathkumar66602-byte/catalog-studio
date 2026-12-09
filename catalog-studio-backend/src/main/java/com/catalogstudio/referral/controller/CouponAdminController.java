package com.catalogstudio.referral.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.referral.dto.CouponProgramSettingsRequest;
import com.catalogstudio.referral.dto.CouponProgramSettingsResponse;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/coupons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin coupons & referrals")
public class CouponAdminController {

    private final CouponSettingsService settingsService;

    @GetMapping("/settings")
    @Operation(summary = "Get coupon & referral feature switches and discount settings")
    public ApiResponse<CouponProgramSettingsResponse> getSettings() {
        return ApiResponse.ok(settingsService.view());
    }

    @PutMapping("/settings")
    @Operation(summary = "Update coupon & referral ON/OFF switches and discount settings")
    public ApiResponse<CouponProgramSettingsResponse> updateSettings(
            @Valid @RequestBody CouponProgramSettingsRequest request
    ) {
        return ApiResponse.ok(
                "Coupon & referral settings saved",
                settingsService.update(request, SecurityUtils.currentUserId()));
    }
}
