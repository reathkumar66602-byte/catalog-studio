package com.catalogstudio.admin.controller;

import com.catalogstudio.admin.dto.ExpiringSubscriptionRow;
import com.catalogstudio.admin.dto.ExpiryNotifyResult;
import com.catalogstudio.admin.service.ExpiringSubscriptionAdminService;
import com.catalogstudio.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/workspace/subscriptions/expiring")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin expiring subscriptions")
public class ExpiringSubscriptionAdminController {

    private final ExpiringSubscriptionAdminService expiringSubscriptionAdminService;

    @GetMapping
    public ApiResponse<Page<ExpiringSubscriptionRow>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "endDate,asc") String sort
    ) {
        return ApiResponse.ok(expiringSubscriptionAdminService.list(q, category, page, size, sort));
    }

    @PostMapping("/{id}/notify")
    public ApiResponse<ExpiryNotifyResult> notifyOne(@PathVariable UUID id) {
        ExpiryNotifyResult result = expiringSubscriptionAdminService.notifyOne(id);
        return ApiResponse.ok(result.message(), result);
    }

    @PostMapping("/notify-page")
    public ApiResponse<ExpiryNotifyResult> notifyPage(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "endDate,asc") String sort
    ) {
        ExpiryNotifyResult result = expiringSubscriptionAdminService.notifyPage(q, category, page, size, sort);
        return ApiResponse.ok(result.message(), result);
    }
}
