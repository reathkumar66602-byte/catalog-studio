package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteResponse.ChannelLine;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.AudienceBand;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.IntervalClass;
import com.catalogstudio.promocampaign.entity.PromoCampaignRateCard;
import com.catalogstudio.promocampaign.repository.PromoCampaignRateCardRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromoCampaignQuoteService {

    public static final String VERSION = "v1";
    private static final RoundingMode MONEY = RoundingMode.HALF_UP;

    private final PromoCampaignRateCardRepository rateCardRepository;
    private final PromoCampaignPricingService pricingService;
    private final PromoCampaignChannelStatus channelStatus;

    @Transactional(readOnly = true)
    public PromoCampaignQuoteResponse quote(PromoCampaignQuoteRequest request) {
        List<Channel> channels = parseChannels(request.channels());
        AudienceBand band = AudienceBand.fromCode(request.audienceBand());
        IntervalClass interval = parseInterval(request.intervalClass());
        int recurrence = request.recurrenceCount() == null ? 1 : request.recurrenceCount();
        if (recurrence < 1 || recurrence > 52) {
            throw ApiException.badRequest("recurrenceCount must be between 1 and 52");
        }

        PromoCampaignPricingService.Pricing pricing = pricingService.current();
        BigDecimal gstRate = money(pricing.gstPercent());

        List<ChannelLine> lines = new ArrayList<>();
        BigDecimal platformCost = BigDecimal.ZERO.setScale(2, MONEY);
        for (Channel channel : channels) {
            BigDecimal cost = resolvePlatformCost(channel, band.code(), recurrence, interval);
            if (cost == null) {
                lines.add(new ChannelLine(channel.name(), BigDecimal.ZERO.setScale(2, MONEY), false));
                throw ApiException.badRequest(
                        "No rate card for " + channel.name() + " / " + band.code()
                                + " / ×" + recurrence + " / " + interval.name());
            }
            lines.add(new ChannelLine(channel.name(), cost, true));
            platformCost = platformCost.add(cost);
        }

        BigDecimal profit = percent(platformCost, pricing.profitPercent());
        BigDecimal subtotalAfterProfit = platformCost.add(profit).setScale(2, MONEY);
        BigDecimal platformFee = percent(subtotalAfterProfit, pricing.platformFeePercent());
        BigDecimal taxable = subtotalAfterProfit.add(platformFee).setScale(2, MONEY);
        BigDecimal gst = percent(taxable, gstRate);
        BigDecimal payable = taxable.add(gst).max(pricing.minimumCharge()).setScale(2, MONEY);

        return new PromoCampaignQuoteResponse(
                channels.stream().map(Enum::name).toList(),
                band.code(),
                recurrence,
                interval.name(),
                platformCost,
                profit,
                subtotalAfterProfit,
                platformFee,
                money(pricing.profitPercent()),
                money(pricing.platformFeePercent()),
                gstRate,
                gst,
                payable,
                pricing.currency(),
                VERSION,
                lines,
                channelStatus.capabilities()
        );
    }

    public BigDecimal resolvePlatformCost(
            Channel channel, String audienceBand, int recurrence, IntervalClass interval
    ) {
        Optional<PromoCampaignRateCard> exact = rateCardRepository
                .findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndVersionLabelAndActiveTrue(
                        channel, audienceBand, recurrence, interval, VERSION);
        if (exact.isPresent()) {
            return money(exact.get().getPlatformCostInr());
        }
        // Interval fallback → SAME_DAY
        if (interval != IntervalClass.SAME_DAY) {
            Optional<PromoCampaignRateCard> sameDay = rateCardRepository
                    .findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndVersionLabelAndActiveTrue(
                            channel, audienceBand, recurrence, IntervalClass.SAME_DAY, VERSION);
            if (sameDay.isPresent()) {
                return money(sameDay.get().getPlatformCostInr());
            }
        }
        // Recurrence fallback → scale single-send price
        if (recurrence > 1) {
            Optional<PromoCampaignRateCard> unit = rateCardRepository
                    .findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndVersionLabelAndActiveTrue(
                            channel, audienceBand, 1, interval, VERSION);
            if (unit.isEmpty() && interval != IntervalClass.SAME_DAY) {
                unit = rateCardRepository
                        .findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndVersionLabelAndActiveTrue(
                                channel, audienceBand, 1, IntervalClass.SAME_DAY, VERSION);
            }
            if (unit.isPresent()) {
                return money(unit.get().getPlatformCostInr())
                        .multiply(BigDecimal.valueOf(recurrence))
                        .setScale(2, MONEY);
            }
        }
        return null;
    }

    public static List<Channel> parseChannels(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            throw ApiException.badRequest("At least one channel is required");
        }
        Set<Channel> set = new LinkedHashSet<>();
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String v = value.trim().toUpperCase(Locale.ROOT);
            if ("ALL".equals(v)) {
                set.add(Channel.EMAIL);
                set.add(Channel.WHATSAPP);
                set.add(Channel.SMS);
                continue;
            }
            try {
                set.add(Channel.valueOf(v));
            } catch (IllegalArgumentException ex) {
                throw ApiException.badRequest("Unknown channel: " + value);
            }
        }
        if (set.isEmpty()) {
            throw ApiException.badRequest("At least one channel is required");
        }
        return List.copyOf(set);
    }

    public static IntervalClass parseInterval(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("intervalClass is required");
        }
        try {
            return IntervalClass.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Unknown intervalClass: " + raw);
        }
    }

    public static String channelsCsv(List<Channel> channels) {
        return String.join(",", channels.stream().map(Enum::name).toList());
    }

    public static List<String> channelsFromCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String part : csv.split(",")) {
            if (part != null && !part.isBlank()) {
                out.add(part.trim().toUpperCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, MONEY);
        }
        return value.setScale(2, MONEY);
    }

    private static BigDecimal percent(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(BigDecimal.valueOf(100), 2, MONEY);
    }
}
