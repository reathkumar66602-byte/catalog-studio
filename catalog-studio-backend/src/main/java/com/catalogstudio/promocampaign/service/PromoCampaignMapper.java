package com.catalogstudio.promocampaign.service;

import com.catalogstudio.promocampaign.dto.PromoCampaignImageResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignPaymentResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignRateCardResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse.ScheduleWave;
import com.catalogstudio.promocampaign.entity.PromoCampaignImage;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRateCard;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.entity.PromoCampaignSchedule;
import java.util.ArrayList;
import java.util.List;

public final class PromoCampaignMapper {

    private PromoCampaignMapper() {}

    public static PromoCampaignResponse toResponse(
            PromoCampaignRequest request,
            List<PromoCampaignImage> images,
            PromoCampaignPayment payment,
            List<PromoCampaignSchedule> schedules
    ) {
        return new PromoCampaignResponse(
                request.getUuid(),
                request.getKind().name(),
                request.getDescription(),
                request.getName(),
                request.getObjective(),
                request.getPromotionalTitle(),
                request.getShortDescription(),
                request.getSmsTemplateShape(),
                request.getSmsGreeting(),
                request.getLandingPageUrl(),
                request.getCtaText(),
                request.getTimezone(),
                request.getStartAt(),
                request.getEndAt(),
                request.getPriority(),
                request.getCouponCode(),
                request.getDiscountDetails(),
                request.getRecipientLimit(),
                request.getRegistrationSort(),
                request.getRegisteredFrom(),
                request.getRegisteredTo(),
                request.getMidJoinDate(),
                request.getInterestMatchMode(),
                csv(request.getAccountTypesCsv()),
                csv(request.getStatesCsv()),
                csv(request.getCitiesCsv()),
                csv(request.getCountriesCsv()),
                longCsv(request.getInterestIdsCsv()),
                request.getAudienceMode() == null ? "FILTER" : request.getAudienceMode(),
                request.getTargetUserIds() == null ? List.of() : List.copyOf(request.getTargetUserIds()),
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()),
                request.getAudienceBand(),
                request.getRecurrenceCount(),
                request.getIntervalClass().name(),
                request.getStatus().name(),
                request.getPlatformCostInr(),
                request.getProfitInr(),
                request.getPlatformFeeInr(),
                request.getGstInr(),
                request.getPayableInr(),
                request.getGstRate(),
                request.getRateCardVersion(),
                request.getQuotedAt(),
                request.getRejectReason(),
                request.getReviewComment(),
                request.getEstimatedAudience(),
                request.getAudienceConfirmedAt(),
                request.getSubmittedAt(),
                request.getApprovedAt(),
                request.getPaidAt(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                images == null ? List.of() : images.stream().map(PromoCampaignMapper::image).toList(),
                payment == null ? null : payment(payment),
                schedules == null ? List.of() : schedules.stream().map(PromoCampaignMapper::wave).toList()
        );
    }

    public static PromoCampaignImageResponse image(PromoCampaignImage image) {
        return new PromoCampaignImageResponse(
                image.getUuid(),
                "/api/v1/files/" + image.getStorageKey(),
                image.getContentType(),
                image.getOriginalName(),
                image.getSortOrder()
        );
    }

    public static PromoCampaignPaymentResponse payment(PromoCampaignPayment payment) {
        return new PromoCampaignPaymentResponse(
                payment.getUuid(),
                payment.getOrderId(),
                payment.getPaymentSessionId(),
                payment.getAmountInr(),
                payment.getStatus().name(),
                payment.getExpiresAt(),
                payment.getPaidAt(),
                payment.getRefundId(),
                payment.getRefundAmountInr(),
                payment.getRefundStatus(),
                payment.getRefundedAt()
        );
    }

    public static ScheduleWave wave(PromoCampaignSchedule schedule) {
        return new ScheduleWave(
                schedule.getUuid(),
                schedule.getWaveIndex(),
                schedule.getRunAt(),
                schedule.getStatus().name(),
                schedule.getSentCount(),
                schedule.getFailedCount()
        );
    }

    public static PromoCampaignRateCardResponse rateCard(PromoCampaignRateCard card) {
        return new PromoCampaignRateCardResponse(
                card.getUuid(),
                card.getChannel().name(),
                card.getAudienceBand(),
                card.getRecurrenceCount(),
                card.getIntervalClass().name(),
                card.getPlatformCostInr(),
                card.isActive(),
                card.getVersionLabel()
        );
    }

    private static List<String> csv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String item : value.split(",")) {
            if (!item.isBlank()) {
                values.add(item.trim());
            }
        }
        return values;
    }

    private static List<Long> longCsv(String value) {
        List<Long> values = new ArrayList<>();
        for (String item : csv(value)) {
            try {
                values.add(Long.valueOf(item));
            } catch (NumberFormatException ignored) {
                // Ignore stale malformed targeting values instead of failing response mapping.
            }
        }
        return values;
    }
}
