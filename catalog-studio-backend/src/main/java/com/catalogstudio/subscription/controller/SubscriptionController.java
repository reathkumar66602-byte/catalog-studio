package com.catalogstudio.subscription.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.subscription.dto.BillingPromoCodeResponse;
import com.catalogstudio.subscription.dto.CheckoutRequest;
import com.catalogstudio.subscription.dto.PaymentCheckoutResponse;
import com.catalogstudio.subscription.dto.PaymentStatusResponse;
import com.catalogstudio.subscription.dto.PriceBreakdown;
import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.subscription.entity.SubscriptionPlan;
import com.catalogstudio.subscription.repository.SubscriptionPlanRepository;
import com.catalogstudio.subscription.service.BillingPromoService;
import com.catalogstudio.subscription.service.PlanQuotaService;
import com.catalogstudio.subscription.service.SubscriptionAccessService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
@Tag(name = "Subscriptions")
public class SubscriptionController {

    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionAccessService accessService;
    private final BillingPromoService billingPromoService;
    private final PlanQuotaService planQuotaService;

    @GetMapping("/plans")
    public ApiResponse<List<Map<String, Object>>> plans() {
        return ApiResponse.ok(planRepository.findByStatusOrderByPriceAsc("ACTIVE").stream()
                .map(this::toPlan)
                .toList());
    }

    @GetMapping("/promos")
    public ApiResponse<List<BillingPromoCodeResponse>> promos() {
        return ApiResponse.ok(billingPromoService.listActiveForCheckout());
    }

    @GetMapping("/current")
    public ApiResponse<SubscriptionStatusResponse> current() {
        return ApiResponse.ok(accessService.statusOf(SecurityUtils.currentUserId()));
    }

    @GetMapping("/quota")
    public ApiResponse<PlanQuotaService.QuotaSnapshot> quota() {
        return ApiResponse.ok(planQuotaService.snapshot(SecurityUtils.currentUserId()));
    }

    @PostMapping("/plans/{name}/quote")
    public ApiResponse<PriceBreakdown> quote(
            @PathVariable String name,
            @RequestBody(required = false) CheckoutRequest request
    ) {
        String promo = request == null ? null : request.promoCode();
        return ApiResponse.ok(accessService.quote(SecurityUtils.currentUserId(), name, promo));
    }

    @PostMapping("/plans/{name}/checkout")
    public ApiResponse<PaymentCheckoutResponse> checkout(
            @PathVariable String name,
            @RequestBody(required = false) CheckoutRequest request
    ) {
        String promo = request == null ? null : request.promoCode();
        String phone = request == null ? null : request.customerPhone();
        String returnOrigin = request == null ? null : request.returnOrigin();
        return ApiResponse.ok(accessService.checkout(SecurityUtils.currentUserId(), name, promo, phone, returnOrigin));
    }

    @GetMapping("/payments/{orderId}")
    public ApiResponse<PaymentStatusResponse> paymentStatus(@PathVariable String orderId) {
        return ApiResponse.ok(accessService.paymentStatus(SecurityUtils.currentUserId(), orderId));
    }

    @PostMapping("/plans/{name}/payment-sent")
    public ApiResponse<SubscriptionStatusResponse> paymentSent(@PathVariable String name) {
        return ApiResponse.ok(accessService.markPaymentSent(SecurityUtils.currentUserId(), name));
    }

    private Map<String, Object> toPlan(SubscriptionPlan plan) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", plan.getUuid());
        row.put("name", plan.getName());
        row.put("price", plan.getPrice());
        row.put("billingCycle", plan.getBillingCycle());
        row.put("features", plan.getFeaturesJson() == null ? Map.of() : plan.getFeaturesJson());
        row.put("status", plan.getStatus());
        boolean purchasable = plan.getPrice() != null
                && plan.getPrice().signum() > 0
                && !"FREE".equalsIgnoreCase(plan.getName());
        row.put("purchasable", purchasable);
        return row;
    }
}
