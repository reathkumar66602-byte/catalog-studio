package com.catalogstudio.analytics.controller;

import com.catalogstudio.analytics.dto.SalesAnalyticsResponse;
import com.catalogstudio.analytics.service.SalesAnalyticsService;
import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPERADMIN', 'ADMIN', 'SELLER', 'USER', 'TEAM_MEMBER')")
@Tag(name = "Sales Analytics")
public class SalesAnalyticsController {

    private final SalesAnalyticsService salesAnalyticsService;

    @GetMapping("/sales")
    public ApiResponse<SalesAnalyticsResponse> sales(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(salesAnalyticsService.forUser(SecurityUtils.currentUserId(), days));
    }
}
