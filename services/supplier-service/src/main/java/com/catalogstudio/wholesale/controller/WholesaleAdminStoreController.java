package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.dto.AdminStoreSummaryResponse;
import com.catalogstudio.wholesale.dto.StoreSeatRequestResponse;
import com.catalogstudio.wholesale.dto.StoreVaultBreakGlassRedeemRequest;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import com.catalogstudio.wholesale.service.WholesaleStoreSeatService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
@RequestMapping("/api/v1/wholesale/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin wholesale stores")
public class WholesaleAdminStoreController {

    private final WholesaleStoreSeatService seatService;
    private final StoreVaultService vaultService;

    @GetMapping("/stores")
    public ApiResponse<Page<AdminStoreSummaryResponse>> stores(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(seatService.listStores(q, page, size));
    }

    @GetMapping("/stores/{storeNumber}")
    public ApiResponse<AdminStoreSummaryResponse> store(@PathVariable long storeNumber) {
        return ApiResponse.ok(seatService.getStore(storeNumber));
    }

    @PutMapping("/stores/{storeNumber}/seat-limit")
    public ApiResponse<AdminStoreSummaryResponse> updateSeatLimit(
            @PathVariable long storeNumber,
            @RequestBody Map<String, Integer> body
    ) {
        Integer limit = body == null ? null : body.get("staffSeatLimit");
        if (limit == null) {
            throw com.catalogstudio.common.exception.ApiException.badRequest("staffSeatLimit is required");
        }
        return ApiResponse.ok(
                "Store seat limit updated",
                seatService.updateSeatLimit(storeNumber, limit, SecurityUtils.currentUserId()));
    }

    @PostMapping("/stores/{storeNumber}/vault/break-glass")
    public ApiResponse<StoreVaultStatusResponse> redeemBreakGlass(
            @PathVariable long storeNumber,
            @Valid @RequestBody StoreVaultBreakGlassRedeemRequest request
    ) {
        return ApiResponse.ok(
                "Support grant accepted. This store stays unlocked until the grant expires.",
                vaultService.redeemBreakGlass(storeNumber, SecurityUtils.currentUserId(), request.grantCode()));
    }

    @GetMapping("/seat-requests")
    public ApiResponse<Page<StoreSeatRequestResponse>> requests(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(seatService.listAdminRequests(status, page, size));
    }

    @PostMapping("/seat-requests/{id}/reject")
    public ApiResponse<StoreSeatRequestResponse> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String note = body == null ? null : body.get("adminNote");
        return ApiResponse.ok("Seat request rejected", seatService.reject(id, SecurityUtils.currentUserId(), note));
    }
}
