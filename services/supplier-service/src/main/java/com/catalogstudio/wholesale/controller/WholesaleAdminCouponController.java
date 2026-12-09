package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.AdminStoreCouponResponse;
import com.catalogstudio.wholesale.service.WholesaleCouponService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wholesale/admin/coupons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin wholesale coupons")
public class WholesaleAdminCouponController {

    private final WholesaleCouponService couponService;

    @GetMapping
    public ApiResponse<List<AdminStoreCouponResponse>> list(
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(couponService.listForAdmin(status));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<AdminStoreCouponResponse> approve(@PathVariable UUID id) {
        return ApiResponse.ok("Store coupon approved", couponService.approve(id, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<AdminStoreCouponResponse> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) RejectCouponRequest request
    ) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.ok("Store coupon rejected", couponService.reject(id, SecurityUtils.currentUserId(), reason));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        couponService.adminDelete(id);
        return ApiResponse.okMessage("Store coupon deleted");
    }

    public record RejectCouponRequest(String reason) {}
}
