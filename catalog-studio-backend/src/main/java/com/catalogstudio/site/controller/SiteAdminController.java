package com.catalogstudio.site.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.site.dto.EnquiryInboxResponse;
import com.catalogstudio.site.dto.EnquiryReplyRequest;
import com.catalogstudio.site.dto.EnquiryStatusRequest;
import com.catalogstudio.site.dto.SitePublicResponse.AdminSiteBundle;
import com.catalogstudio.site.dto.SitePublicResponse.EnquiryAdminResponse;
import com.catalogstudio.site.dto.SitePublicResponse.SiteSettingsResponse;
import com.catalogstudio.site.dto.SiteSettingsRequest;
import com.catalogstudio.site.service.SiteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/admin/site")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin site")
public class SiteAdminController {

    private final SiteService siteService;

    @GetMapping
    public ApiResponse<AdminSiteBundle> bundle() {
        return ApiResponse.ok(siteService.adminBundle());
    }

    @GetMapping("/enquiries")
    public ApiResponse<EnquiryInboxResponse> enquiries(
            @RequestParam(defaultValue = "NEW") String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(siteService.listEnquiries(status, q, page, size));
    }

    @PutMapping
    public ApiResponse<SiteSettingsResponse> updateSettings(@Valid @RequestBody SiteSettingsRequest request) {
        return ApiResponse.ok("Website settings saved", siteService.updateSettings(request));
    }

    @PostMapping("/enquiries/{id}/status")
    public ApiResponse<EnquiryAdminResponse> enquiryStatus(
            @PathVariable UUID id,
            @Valid @RequestBody EnquiryStatusRequest request
    ) {
        return ApiResponse.ok(siteService.updateEnquiryStatus(id, request));
    }

    @PostMapping("/enquiries/{id}/reply")
    public ApiResponse<EnquiryAdminResponse> enquiryReply(
            @PathVariable UUID id,
            @Valid @RequestBody EnquiryReplyRequest request
    ) {
        return ApiResponse.ok("Reply sent", siteService.replyToEnquiry(id, request));
    }
}
