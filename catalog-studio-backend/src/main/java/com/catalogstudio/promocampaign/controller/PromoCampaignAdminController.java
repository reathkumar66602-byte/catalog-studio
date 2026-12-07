package com.catalogstudio.promocampaign.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignAnalyticsResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignChangesRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignRateCardResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignRateCardUpdateRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignRejectRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse;
import com.catalogstudio.promocampaign.service.PromoCampaignAdminService;
import com.catalogstudio.promocampaign.service.PromoCampaignAnalyticsService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/promo-campaigns")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class PromoCampaignAdminController {

    private final PromoCampaignAdminService adminService;
    private final PromoCampaignAnalyticsService analyticsService;

    @GetMapping
    public ApiResponse<List<PromoCampaignResponse>> list(
            @RequestParam(value = "status", required = false) String status
    ) {
        return ApiResponse.ok(adminService.list(status));
    }

    @GetMapping("/analytics")
    public ApiResponse<PromoCampaignAnalyticsResponse> analytics() {
        return ApiResponse.ok(analyticsService.adminOverview());
    }

    @GetMapping("/{id}")
    public ApiResponse<PromoCampaignResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(adminService.get(id));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<PromoCampaignResponse> approve(@PathVariable UUID id) {
        return ApiResponse.ok("Approved — payment link created", adminService.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<PromoCampaignResponse> reject(
            @PathVariable UUID id,
            @Valid @RequestBody PromoCampaignRejectRequest body
    ) {
        return ApiResponse.ok("Rejected", adminService.reject(id, body));
    }

    @PostMapping("/{id}/request-changes")
    public ApiResponse<PromoCampaignResponse> requestChanges(
            @PathVariable UUID id,
            @Valid @RequestBody PromoCampaignChangesRequest body
    ) {
        return ApiResponse.ok("Changes requested", adminService.requestChanges(id, body.comment()));
    }

    @PostMapping("/{id}/resend-payment")
    public ApiResponse<PromoCampaignResponse> resendPayment(@PathVariable UUID id) {
        return ApiResponse.ok("Payment link resent", adminService.resendPayment(id));
    }

    @GetMapping("/rate-cards")
    public ApiResponse<List<PromoCampaignRateCardResponse>> rateCards() {
        return ApiResponse.ok(adminService.listRateCards());
    }

    @PutMapping("/rate-cards/{id}")
    public ApiResponse<PromoCampaignRateCardResponse> updateRateCard(
            @PathVariable UUID id,
            @Valid @RequestBody PromoCampaignRateCardUpdateRequest body
    ) {
        return ApiResponse.ok("Rate card updated", adminService.updateRateCard(id, body));
    }
}
