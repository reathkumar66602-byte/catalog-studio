package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.entity.PromoCampaignPricingSettings;
import com.catalogstudio.promocampaign.repository.PromoCampaignPricingSettingsRepository;
import com.catalogstudio.subscription.service.BillingSettingsService;
import com.catalogstudio.user.entity.User;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromoCampaignPricingService {

    private final PromoCampaignPricingSettingsRepository repository;
    private final BillingSettingsService billingSettingsService;

    @Transactional(readOnly = true)
    public Pricing current() {
        PromoCampaignPricingSettings settings = repository
                .findFirstByActiveTrueOrderByUpdatedAtDescIdDesc()
                .orElseThrow(() -> ApiException.badRequest("Active campaign pricing settings are not configured"));
        BigDecimal gst = settings.getGstPercent() == null
                ? billingSettingsService.current().getGstPercent()
                : settings.getGstPercent();
        return new Pricing(
                nonNegative(settings.getProfitPercent()),
                nonNegative(settings.getPlatformFeePercent()),
                nonNegative(gst),
                nonNegative(settings.getMinimumChargeInr()),
                nonNegative(settings.getEmailProviderCostInr() == null
                        ? new BigDecimal("0.0500") : settings.getEmailProviderCostInr()),
                nonNegative(settings.getWhatsappProviderCostInr() == null
                        ? new BigDecimal("0.9500") : settings.getWhatsappProviderCostInr()),
                nonNegative(settings.getSmsProviderCostInr() == null
                        ? new BigDecimal("0.2000") : settings.getSmsProviderCostInr()),
                settings.getCurrency()
        );
    }

    /**
     * Mutation entry point for the SuperAdmin API. Authorization belongs on the
     * controller endpoint that exposes this operation.
     */
    @Transactional
    public PromoCampaignPricingSettings update(
            Long id,
            BigDecimal profitPercent,
            BigDecimal platformFeePercent,
            BigDecimal gstPercent,
            BigDecimal minimumCharge,
            String currency,
            User actor
    ) {
        PromoCampaignPricingSettings settings = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Campaign pricing settings not found"));
        settings.setProfitPercent(nonNegative(profitPercent));
        settings.setPlatformFeePercent(nonNegative(platformFeePercent));
        settings.setGstPercent(gstPercent == null ? null : nonNegative(gstPercent));
        settings.setMinimumChargeInr(nonNegative(minimumCharge));
        if (currency != null && !currency.isBlank()) {
            settings.setCurrency(currency.trim().toUpperCase());
        }
        settings.setUpdatedBy(actor);
        return repository.save(settings);
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO);
    }

    public record Pricing(
            BigDecimal profitPercent,
            BigDecimal platformFeePercent,
            BigDecimal gstPercent,
            BigDecimal minimumCharge,
            BigDecimal emailProviderCostInr,
            BigDecimal whatsappProviderCostInr,
            BigDecimal smsProviderCostInr,
            String currency
    ) {}
}
