package com.catalogstudio.promocampaign.dto;

import java.math.BigDecimal;
import java.util.List;

public record PromoCampaignQuoteResponse(
        List<String> channels,
        String audienceBand,
        int recurrenceCount,
        String intervalClass,
        int recipientCount,
        boolean customVolumePriced,
        BigDecimal platformCostInr,
        BigDecimal profitInr,
        BigDecimal subtotalInr,
        BigDecimal platformFeeInr,
        BigDecimal profitPercent,
        BigDecimal platformFeePercent,
        BigDecimal gstRate,
        BigDecimal gstInr,
        BigDecimal payableInr,
        BigDecimal estimatedProviderCostInr,
        BigDecimal estimatedMarginInr,
        String currency,
        String rateCardVersion,
        String pricingNote,
        List<ChannelLine> lines,
        List<ChannelCapability> capabilities
) {
    public record ChannelLine(
            String channel,
            BigDecimal platformCostInr,
            BigDecimal unitCostInr,
            int recipientCount,
            BigDecimal estimatedProviderCostInr,
            BigDecimal estimatedMarginInr,
            boolean rateFound,
            String note
    ) {}

    public record ChannelCapability(
            String channel,
            String status,
            String note
    ) {}
}
