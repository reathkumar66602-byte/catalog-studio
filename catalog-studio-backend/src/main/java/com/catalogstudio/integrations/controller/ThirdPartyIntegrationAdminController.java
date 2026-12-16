package com.catalogstudio.integrations.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.integrations.dto.ThirdPartyIntegrationDto;
import com.catalogstudio.integrations.dto.ThirdPartyIntegrationsDashboardDto;
import com.catalogstudio.integrations.dto.UpdateThirdPartyIntegrationRequest;
import com.catalogstudio.integrations.service.ThirdPartyIntegrationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Super-admin third-party vendor control plane (balances, renewals, feature map).
 * ADMIN access can be granted later via RBAC without changing the API contract.
 */
@RestController
@RequestMapping("/api/v1/admin/integrations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPERADMIN')")
@Tag(name = "Admin Third-Party Integrations")
public class ThirdPartyIntegrationAdminController {

    private final ThirdPartyIntegrationService integrationService;

    @GetMapping
    public ApiResponse<ThirdPartyIntegrationsDashboardDto> dashboard() {
        return ApiResponse.ok(integrationService.dashboard());
    }

    @PutMapping("/{serviceKey}")
    public ApiResponse<ThirdPartyIntegrationDto> update(
            @PathVariable String serviceKey,
            @Valid @RequestBody UpdateThirdPartyIntegrationRequest request) {
        return ApiResponse.ok(integrationService.update(serviceKey, request));
    }
}
