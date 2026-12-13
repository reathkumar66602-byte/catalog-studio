package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.notification.service.UserNotificationService;
import com.catalogstudio.promocampaign.dto.PromoCampaignRateCardResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignRateCardUpdateRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignRejectRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRateCard;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.entity.PromoCampaignReview;
import com.catalogstudio.promocampaign.repository.PromoCampaignRateCardRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRequestRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignReviewRepository;
import com.catalogstudio.user.entity.User;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PromoCampaignAdminService {

    private static final Set<RequestStatus> APPROVABLE = EnumSet.of(RequestStatus.PENDING_APPROVAL);
    /** Reject before or after payment. Paid campaigns auto-refund via Cashfree. */
    private static final Set<RequestStatus> REJECTABLE = EnumSet.of(
            RequestStatus.PENDING_APPROVAL,
            RequestStatus.CHANGES_REQUESTED,
            RequestStatus.APPROVED_AWAITING_PAYMENT,
            RequestStatus.PAYMENT_EXPIRED,
            RequestStatus.PAID,
            RequestStatus.SCHEDULED,
            RequestStatus.RUNNING,
            RequestStatus.PAUSED);

    private final PromoCampaignRequestRepository requestRepository;
    private final PromoCampaignRateCardRepository rateCardRepository;
    private final PromoCampaignReviewRepository reviewRepository;
    private final PromoCampaignService promoCampaignService;
    private final PromoCampaignPaymentService paymentService;
    private final PromoCampaignChannelStatus channelStatus;
    private final UserNotificationService notificationService;

    @Transactional(readOnly = true)
    public List<PromoCampaignResponse> list(String statusFilter) {
        if (StringUtils.hasText(statusFilter)) {
            RequestStatus status;
            try {
                status = RequestStatus.valueOf(statusFilter.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw ApiException.badRequest("Unknown status filter");
            }
            return requestRepository.findByStatusInOrderByCreatedAtDesc(List.of(status)).stream()
                    .map(promoCampaignService::toResponse)
                    .toList();
        }
        return requestRepository.findTop100ByOrderByCreatedAtDesc().stream()
                .map(promoCampaignService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromoCampaignResponse get(UUID id) {
        return promoCampaignService.toResponse(promoCampaignService.requireByUuid(id));
    }

    @Transactional
    public PromoCampaignResponse approve(UUID id) {
        PromoCampaignRequest request = promoCampaignService.requireByUuid(id);
        if (!APPROVABLE.contains(request.getStatus())) {
            throw ApiException.badRequest("Only PENDING_APPROVAL requests can be approved");
        }
        User admin = promoCampaignService.requireCurrentUser();
        // Re-freeze quote at approval time? Keep submitted freeze; validate still payable.
        if (request.getPayableInr() == null || request.getPayableInr().signum() <= 0) {
            throw ApiException.badRequest("Request is missing a payable quote");
        }
        for (var channel : PromoCampaignQuoteService.parseChannels(
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()))) {
            if (!channelStatus.dispatchReady(channel)) {
                throw ApiException.badRequest(channelStatus.blockerMessage(channel));
            }
        }
        request.setApprovedBy(admin);
        request.setApprovedAt(Instant.now());
        promoCampaignService.transition(request, RequestStatus.APPROVED_AWAITING_PAYMENT, admin, "Approved");
        // Cashfree checkout is created when the seller pays (mobile collected at payment, like subscriptions).
        paymentService.notifyApprovedAwaitingPayment(request);
        notificationService.notify(
                request.getRequester().getId(),
                "CAMPAIGN",
                "Promotion approved — pay to send",
                "Your promotion was approved. Open it and pay to start sending.",
                "/promo-campaigns/" + request.getUuid());
        return promoCampaignService.toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse reject(UUID id, PromoCampaignRejectRequest body) {
        PromoCampaignRequest request = promoCampaignService.requireByUuid(id);
        if (!REJECTABLE.contains(request.getStatus())) {
            throw ApiException.badRequest(
                    "Campaign can only be rejected before completion (pending, awaiting payment, paid, or running)");
        }
        if (request.getStatus() == RequestStatus.COMPLETED) {
            throw ApiException.badRequest("Completed campaigns cannot be rejected");
        }
        User admin = promoCampaignService.requireCurrentUser();
        String reason = body.reason().trim();
        request.setRejectReason(reason);
        promoCampaignService.cancelOpenSchedules(request, "Rejected: " + reason);
        PromoCampaignPayment refund = paymentService.refundPaidOrCancelOpen(
                request, "Campaign rejected — " + reason);
        String note = reason;
        if (refund != null) {
            note = reason + " · refund " + refund.getStatus().name()
                    + (refund.getRefundId() == null ? "" : " · " + refund.getRefundId());
        }
        reviewRepository.save(PromoCampaignReview.builder()
                .request(request)
                .action(PromoCampaignReview.Action.REJECT)
                .comment(note)
                .actor(admin)
                .build());
        promoCampaignService.transition(request, RequestStatus.REJECTED, admin, note);
        notificationService.notify(
                request.getRequester().getId(),
                "CAMPAIGN",
                refund == null ? "Campaign rejected" : "Campaign rejected — refund initiated",
                note,
                "/promo-campaigns/" + request.getUuid());
        return promoCampaignService.toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse requestChanges(UUID id, String comment) {
        PromoCampaignRequest request = promoCampaignService.requireByUuid(id);
        if (request.getStatus() != RequestStatus.PENDING_APPROVAL) {
            throw ApiException.badRequest("Only PENDING_APPROVAL requests can have changes requested");
        }
        User admin = promoCampaignService.requireCurrentUser();
        String cleanComment = comment == null ? "" : comment.trim();
        if (cleanComment.isBlank()) {
            throw ApiException.badRequest("Review comment is required");
        }
        request.setReviewComment(cleanComment);
        reviewRepository.save(PromoCampaignReview.builder()
                .request(request)
                .action(PromoCampaignReview.Action.REQUEST_CHANGES)
                .comment(cleanComment)
                .actor(admin)
                .build());
        promoCampaignService.transition(
                request, RequestStatus.CHANGES_REQUESTED, admin, "Changes requested: " + cleanComment);
        notificationService.notify(
                request.getRequester().getId(),
                "CAMPAIGN",
                "Campaign changes requested",
                cleanComment,
                "/promo-campaigns/" + request.getUuid());
        return promoCampaignService.toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse resendPayment(UUID id) {
        PromoCampaignRequest request = promoCampaignService.requireByUuid(id);
        if (request.getStatus() != RequestStatus.APPROVED_AWAITING_PAYMENT
                && request.getStatus() != RequestStatus.PAYMENT_EXPIRED) {
            throw ApiException.badRequest("Payment can only be resent when awaiting payment or expired");
        }
        User admin = promoCampaignService.requireCurrentUser();
        if (request.getStatus() == RequestStatus.PAYMENT_EXPIRED) {
            promoCampaignService.transition(request, RequestStatus.APPROVED_AWAITING_PAYMENT, admin, "Payment reminder sent");
        }
        // Do not create Cashfree here — seller enters mobile and starts checkout themselves.
        paymentService.notifyApprovedAwaitingPayment(request);
        promoCampaignService.recordEvent(request, request.getStatus(), request.getStatus(), admin,
                "Payment reminder sent");
        notificationService.notify(
                request.getRequester().getId(),
                "CAMPAIGN",
                "Complete payment for your promotion",
                "Open your promotion and pay to start sending.",
                "/promo-campaigns/" + request.getUuid());
        return promoCampaignService.toResponse(request);
    }

    @Transactional(readOnly = true)
    public List<PromoCampaignRateCardResponse> listRateCards() {
        return rateCardRepository.findByActiveTrueOrderByChannelAscAudienceBandAscRecurrenceCountAsc().stream()
                .map(PromoCampaignMapper::rateCard)
                .toList();
    }

    @Transactional
    public PromoCampaignRateCardResponse updateRateCard(UUID id, PromoCampaignRateCardUpdateRequest body) {
        PromoCampaignRateCard card = rateCardRepository.findByUuid(id)
                .orElseThrow(() -> ApiException.notFound("Rate card not found"));
        card.setPlatformCostInr(body.platformCostInr());
        if (body.active() != null) {
            card.setActive(body.active());
        }
        return PromoCampaignMapper.rateCard(rateCardRepository.save(card));
    }
}
