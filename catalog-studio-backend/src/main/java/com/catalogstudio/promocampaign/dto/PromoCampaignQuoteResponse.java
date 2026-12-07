package com.catalogstudio.promocampaign.dto;

import java.math.BigDecimal;
import java.util.List;

public record PromoCampaignQuoteResponse(
        List<String> channels,
        String audienceBand,
        int recurrenceCount,
        String intervalClass,
        BigDecimal platformCostInr,
        BigDecimal profitInr,
        BigDecimal subtotalInr,
        BigDecimal platformFeeInr,
        BigDecimal profitPercent,
        BigDecimal platformFeePercent,
        BigDecimal gstRate,
        BigDecimal gstInr,
        BigDecimal payableInr,
        String currency,
        String rateCardVersion,
        List<ChannelLine> lines,
        List<ChannelCapability> capabilities
) {
    public record ChannelLine(
            String channel,
            BigDecimal platformCostInr,
            boolean rateFound
    ) {}

    public record ChannelCapability(
            String channel,
            String status,
            String note
    ) {}
}
