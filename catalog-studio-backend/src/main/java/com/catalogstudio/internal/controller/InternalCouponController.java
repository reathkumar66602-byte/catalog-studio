package com.catalogstudio.internal.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.internal.InternalApiSupport;
import com.catalogstudio.referral.dto.CouponProgramSettingsResponse;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/coupons")
@RequiredArgsConstructor
public class InternalCouponController {

    private final InternalApiSupport internalApiSupport;
    private final CouponSettingsService settingsService;
    private final RewardCouponService rewardCouponService;

    @GetMapping("/config")
    public ApiResponse<CouponProgramSettingsResponse> config(HttpServletRequest request) {
        internalApiSupport.requireInternalKey(request);
        return ApiResponse.ok(settingsService.view());
    }

    @PostMapping("/reward/preview")
    public ApiResponse<RewardDiscountQuote> preview(
            @Valid @RequestBody RewardPreviewRequest body,
            HttpServletRequest request
    ) {
        internalApiSupport.requireInternalKey(request);
        return ApiResponse.ok(rewardCouponService.quoteForUser(
                body.userId(), body.code(), body.subtotal(), body.orderRef()));
    }

    @PostMapping("/reward/redeem")
    public ApiResponse<RewardDiscountQuote> redeem(
            @Valid @RequestBody RewardRedeemRequest body,
            HttpServletRequest request
    ) {
        internalApiSupport.requireInternalKey(request);
        return ApiResponse.ok(rewardCouponService.redeemAtomically(
                body.userId(), body.code(), body.subtotal(), body.paymentType(), body.reference()));
    }

    public record RewardPreviewRequest(
            @NotNull Long userId,
            @NotBlank String code,
            @NotNull @DecimalMin("0.00") BigDecimal subtotal,
            String orderRef
    ) {}

    public record RewardRedeemRequest(
            @NotNull Long userId,
            @NotBlank String code,
            @NotNull @DecimalMin("0.00") BigDecimal subtotal,
            @NotBlank String paymentType,
            @NotBlank String reference
    ) {}
}
