package com.catalogstudio.referral.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.referral.dto.CouponProgramSettingsResponse;
import com.catalogstudio.referral.dto.MyReferralSummaryResponse;
import com.catalogstudio.referral.dto.ReferralLookupResponse;
import com.catalogstudio.referral.dto.RewardCouponResponse;
import com.catalogstudio.referral.service.CouponSettingsService;
import com.catalogstudio.referral.service.ReferralService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/referrals")
@RequiredArgsConstructor
@Tag(name = "Referrals")
public class ReferralController {

    private final ReferralService referralService;
    private final CouponSettingsService settingsService;
    private final RewardCouponService rewardCouponService;

    @GetMapping("/config")
    @Operation(summary = "Public coupon & referral feature switches and reward configuration")
    public ApiResponse<CouponProgramSettingsResponse> config() {
        return ApiResponse.ok(settingsService.view());
    }

    @GetMapping("/me")
    @Operation(summary = "Current user's referral code, share link, reward coupons, and referral history")
    public ApiResponse<MyReferralSummaryResponse> me() {
        return ApiResponse.ok(referralService.mySummary(SecurityUtils.currentUserId()));
    }

    @GetMapping("/me/coupons")
    @Operation(summary = "Current user's active single-use reward coupons available for checkout")
    public ApiResponse<List<RewardCouponResponse>> myActiveCoupons() {
        return ApiResponse.ok(rewardCouponService.listActiveForUser(SecurityUtils.currentUserId()));
    }

    @PostMapping("/me/coupons/quote")
    @Operation(summary = "Preview a single-use reward coupon discount for any payable amount")
    public ApiResponse<RewardCouponPreviewResponse> quoteMyCoupon(
            @Valid @RequestBody RewardCouponQuoteRequest body
    ) {
        BigDecimal base = body.amount().setScale(2, RoundingMode.HALF_UP);
        RewardDiscountQuote quote = rewardCouponService.quoteForUser(
                SecurityUtils.currentUserId(), body.code(), base, body.orderRef());
        BigDecimal finalAmount = base.subtract(quote.discountAmount())
                .max(BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
        return ApiResponse.ok(new RewardCouponPreviewResponse(
                quote.code(),
                quote.discountType(),
                quote.discountValue(),
                base,
                quote.discountAmount(),
                finalAmount,
                quote.label()
        ));
    }

    @GetMapping("/{code}")
    @Operation(summary = "Validate a referral or coupon code")
    public ApiResponse<ReferralLookupResponse> lookup(@PathVariable String code) {
        ReferralLookupResponse data = referralService.lookup(code);
        return ApiResponse.ok(data.valid() ? "Referral code applied" : "Referral code is invalid", data);
    }

    public record RewardCouponQuoteRequest(
            @NotBlank String code,
            @NotNull @DecimalMin("1.00") BigDecimal amount,
            String orderRef
    ) {}

    public record RewardCouponPreviewResponse(
            String code,
            String discountType,
            BigDecimal discountValue,
            BigDecimal baseAmount,
            BigDecimal discountAmount,
            BigDecimal finalAmount,
            String label
    ) {}
}
