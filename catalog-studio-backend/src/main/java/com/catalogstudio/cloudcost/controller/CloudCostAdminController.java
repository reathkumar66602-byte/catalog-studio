package com.catalogstudio.cloudcost.controller;

import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.BalanceSnapshot;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.PaymentRow;
import com.catalogstudio.cloudcost.dto.GcpCloudBalanceRequest;
import com.catalogstudio.cloudcost.dto.GcpCloudPaymentRequest;
import com.catalogstudio.cloudcost.service.CloudCostService;
import com.catalogstudio.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/cloud-cost")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPERADMIN')")
@Tag(name = "Admin Cloud Cost")
public class CloudCostAdminController {

    private final CloudCostService cloudCostService;

    @GetMapping
    public ApiResponse<CloudCostDashboardResponse> dashboard(
            @RequestParam(defaultValue = "false") boolean refresh
    ) {
        return ApiResponse.ok(cloudCostService.dashboard(refresh));
    }

    @PostMapping("/payments")
    public ApiResponse<PaymentRow> addPayment(@Valid @RequestBody GcpCloudPaymentRequest request) {
        return ApiResponse.ok(cloudCostService.addPayment(request));
    }

    @DeleteMapping("/payments/{id}")
    public ApiResponse<Void> deletePayment(@PathVariable Long id) {
        cloudCostService.deletePayment(id);
        return ApiResponse.okMessage("Payment removed");
    }

    @PutMapping("/balance")
    public ApiResponse<BalanceSnapshot> saveBalance(@Valid @RequestBody GcpCloudBalanceRequest request) {
        return ApiResponse.ok(cloudCostService.saveBalance(request));
    }
}
