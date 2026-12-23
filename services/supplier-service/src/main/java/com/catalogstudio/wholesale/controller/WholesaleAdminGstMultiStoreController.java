package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowRequest;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowResponse;
import com.catalogstudio.wholesale.service.GstMultiStoreAllowService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wholesale/admin/gst-multi-store")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPERADMIN')")
@Tag(name = "Super admin GST multi-store allowlist")
public class WholesaleAdminGstMultiStoreController {

    private final GstMultiStoreAllowService allowService;

    @GetMapping
    public ApiResponse<List<GstMultiStoreAllowResponse>> list() {
        return ApiResponse.ok(allowService.list());
    }

    @PostMapping
    public ApiResponse<GstMultiStoreAllowResponse> allow(@Valid @RequestBody GstMultiStoreAllowRequest request) {
        GstMultiStoreAllowResponse saved = allowService.allow(SecurityUtils.currentUserId(), request);
        return ApiResponse.ok(
                "GSTIN saved. This GSTIN may open up to " + saved.maxStoreCount() + " stores.",
                saved);
    }

    @PutMapping("/{gstin}")
    public ApiResponse<GstMultiStoreAllowResponse> update(
            @PathVariable String gstin,
            @Valid @RequestBody GstMultiStoreAllowRequest request
    ) {
        GstMultiStoreAllowResponse saved = allowService.update(SecurityUtils.currentUserId(), gstin, request);
        return ApiResponse.ok(
                "GSTIN cap updated. This GSTIN may open up to " + saved.maxStoreCount() + " stores.",
                saved);
    }

    @DeleteMapping("/{gstin}")
    public ApiResponse<Void> revoke(@PathVariable String gstin) {
        allowService.revoke(gstin);
        return ApiResponse.okMessage("GSTIN removed from the multi-store allowlist. Existing stores stay open.");
    }
}
