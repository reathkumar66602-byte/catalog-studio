package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.dto.PromoCampaignPageResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse;
import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.promocampaign.dto.PromoCampaignUpsertRequest;
import com.catalogstudio.promocampaign.dto.PromoSmsPreviewRequest;
import com.catalogstudio.promocampaign.dto.PromoSmsPreviewResponse;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.AudienceBand;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.IntervalClass;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Kind;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.PaymentStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignImage;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.entity.PromoCampaignSchedule;
import com.catalogstudio.promocampaign.entity.PromoCampaignStatusEvent;
import com.catalogstudio.promocampaign.repository.PromoCampaignImageRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignPaymentRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRequestRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignScheduleRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignStatusEventRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.ScheduleStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PromoCampaignService {

    private static final int MAX_IMAGES = 10;
    private static final Set<RequestStatus> EDITABLE = EnumSet.of(
            RequestStatus.DRAFT, RequestStatus.REJECTED, RequestStatus.CHANGES_REQUESTED);
    private static final Set<RequestStatus> CANCELABLE = EnumSet.of(
            RequestStatus.DRAFT,
            RequestStatus.PENDING_APPROVAL,
            RequestStatus.CHANGES_REQUESTED,
            RequestStatus.REJECTED,
            RequestStatus.APPROVED_AWAITING_PAYMENT,
            RequestStatus.PAYMENT_EXPIRED,
            RequestStatus.PAID,
            RequestStatus.SCHEDULED,
            RequestStatus.RUNNING,
            RequestStatus.PAUSED);

    private final PromoCampaignRequestRepository requestRepository;
    private final PromoCampaignImageRepository imageRepository;
    private final PromoCampaignPaymentRepository paymentRepository;
    private final PromoCampaignScheduleRepository scheduleRepository;
    private final PromoCampaignStatusEventRepository statusEventRepository;
    private final PromoCampaignQuoteService quoteService;
    private final PromoCampaignChannelStatus channelStatus;
    private final SmsOutboundService smsOutboundService;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final ObjectProvider<PromoCampaignPaymentService> paymentServiceProvider;

    @Transactional(readOnly = true)
    public PromoSmsPreviewResponse previewSms(PromoSmsPreviewRequest request) {
        SmsOutboundService.SmsPreview preview = smsOutboundService.preview(
                request.smsTemplateShape(), request.smsGreeting());
        return new PromoSmsPreviewResponse(
                preview.compatible(),
                preview.shape(),
                preview.greetingUsed(),
                preview.finalSmsBody(),
                preview.templateId(),
                preview.whitelistUrl(),
                preview.note(),
                preview.issues());
    }

    @Transactional(readOnly = true)
    public PromoCampaignQuoteResponse quote(PromoCampaignQuoteRequest request) {
        return quoteService.quote(request);
    }

    @Transactional(readOnly = true)
    public List<PromoCampaignResponse> listMine() {
        Long userId = SecurityUtils.currentUserId();
        // Lightweight: skip per-row images/schedules/payment lookups (N+1).
        return requestRepository.findByRequester_IdOrderByCreatedAtDesc(userId).stream()
                .map(this::toListResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromoCampaignPageResponse listMinePaged(int page, int size, List<String> statuses) {
        Long userId = SecurityUtils.currentUserId();
        int boundedSize = Math.max(1, Math.min(size <= 0 ? 20 : size, 50));
        int boundedPage = Math.max(0, page);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);
        Page<PromoCampaignRequest> result;
        if (statuses == null || statuses.isEmpty()) {
            result = requestRepository.findByRequester_IdOrderByCreatedAtDesc(userId, pageable);
        } else {
            List<RequestStatus> parsed = new ArrayList<>();
            for (String raw : statuses) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                try {
                    parsed.add(RequestStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    // skip unknown
                }
            }
            if (parsed.isEmpty()) {
                result = requestRepository.findByRequester_IdOrderByCreatedAtDesc(userId, pageable);
            } else {
                result = requestRepository.findByRequester_IdAndStatusInOrderByCreatedAtDesc(
                        userId, parsed, pageable);
            }
        }
        List<PromoCampaignResponse> content = result.getContent().stream()
                .map(this::toListResponse)
                .toList();
        return new PromoCampaignPageResponse(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public PromoCampaignResponse getMine(UUID id) {
        return toResponse(requireOwned(id));
    }

    @Transactional
    public PromoCampaignResponse create(PromoCampaignUpsertRequest body) {
        User requester = requireCurrentUser();
        PromoCampaignRequest request = applyFields(new PromoCampaignRequest(), body);
        request.setRequester(requester);
        request.setStatus(RequestStatus.DRAFT);
        request = requestRepository.save(request);
        recordEvent(request, null, RequestStatus.DRAFT, requester, "Created");
        freezeQuote(request, body);
        boolean submit = Boolean.TRUE.equals(body.submit());
        if (submit) {
            return submitInternal(request);
        }
        return toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse update(UUID id, PromoCampaignUpsertRequest body) {
        PromoCampaignRequest request = requireOwned(id);
        if (!EDITABLE.contains(request.getStatus())) {
            throw ApiException.badRequest("Only DRAFT, REJECTED, or CHANGES_REQUESTED requests can be edited");
        }
        RequestStatus from = request.getStatus();
        applyFields(request, body);
        if (from == RequestStatus.REJECTED) {
            transition(request, RequestStatus.DRAFT, requireCurrentUser(), "Edited after reject");
        }
        freezeQuote(request, body);
        requestRepository.save(request);
        if (Boolean.TRUE.equals(body.submit())) {
            return submitInternal(request);
        }
        return toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse submit(UUID id) {
        return submitInternal(requireOwned(id));
    }

    /** Seller starts Cashfree checkout (mobile collected here, same as subscription pay). */
    @Transactional
    public PromoCampaignResponse checkout(UUID id, String customerPhone, String couponCode) {
        PromoCampaignRequest request = requireOwned(id);
        paymentServiceProvider.getObject().createCheckout(
                request, requireCurrentUser(), couponCode, customerPhone);
        return toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse cancel(UUID id) {
        PromoCampaignRequest request = requireOwned(id);
        if (!CANCELABLE.contains(request.getStatus()) || request.getStatus() == RequestStatus.COMPLETED) {
            throw ApiException.badRequest("This request can no longer be cancelled");
        }
        cancelOpenSchedules(request, "Cancelled by requester");
        PromoCampaignPayment refund = paymentServiceProvider.getObject()
                .refundPaidOrCancelOpen(request, "Campaign cancelled — auto refund to source account");
        String note = "Cancelled by requester";
        if (refund != null) {
            note = note + " · refund " + refund.getStatus().name();
        }
        transition(request, RequestStatus.CANCELLED, requireCurrentUser(), note);
        return toResponse(request);
    }

    @Transactional
    public void cancelOpenSchedules(PromoCampaignRequest request, String reason) {
        for (PromoCampaignSchedule schedule : scheduleRepository.findByRequest_IdOrderByWaveIndexAsc(request.getId())) {
            if (schedule.getStatus() == ScheduleStatus.PENDING || schedule.getStatus() == ScheduleStatus.RUNNING) {
                schedule.setStatus(ScheduleStatus.CANCELLED);
                schedule.setLastError(reason);
                schedule.setFinishedAt(Instant.now());
                scheduleRepository.save(schedule);
            }
        }
    }

    @Transactional
    public PromoCampaignResponse uploadImage(UUID id, MultipartFile file) {
        PromoCampaignRequest request = requireOwned(id);
        if (!EDITABLE.contains(request.getStatus()) && request.getStatus() != RequestStatus.PENDING_APPROVAL) {
            throw ApiException.badRequest("Images can only be changed before approval");
        }
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Image file is required");
        }
        long count = imageRepository.countByRequest_Id(request.getId());
        if (count >= MAX_IMAGES) {
            throw ApiException.badRequest("You can upload up to " + MAX_IMAGES + " images");
        }
        StorageService.StoredFile stored = storageService.store(file);
        PromoCampaignImage image = PromoCampaignImage.builder()
                .request(request)
                .storageKey(stored.storageKey())
                .contentType(stored.contentType())
                .originalName(file.getOriginalFilename())
                .sortOrder((int) count)
                .build();
        imageRepository.save(image);
        return toResponse(request);
    }

    @Transactional
    public PromoCampaignResponse deleteImage(UUID id, UUID imageId) {
        PromoCampaignRequest request = requireOwned(id);
        if (!EDITABLE.contains(request.getStatus()) && request.getStatus() != RequestStatus.PENDING_APPROVAL) {
            throw ApiException.badRequest("Images can only be changed before approval");
        }
        PromoCampaignImage image = imageRepository.findByUuidAndRequest_Id(imageId, request.getId())
                .orElseThrow(() -> ApiException.notFound("Image not found"));
        imageRepository.delete(image);
        return toResponse(request);
    }

    private PromoCampaignResponse submitInternal(PromoCampaignRequest request) {
        if (!EDITABLE.contains(request.getStatus()) && request.getStatus() != RequestStatus.DRAFT) {
            if (request.getStatus() == RequestStatus.PENDING_APPROVAL) {
                return toResponse(request);
            }
            throw ApiException.badRequest("Only DRAFT, REJECTED, or CHANGES_REQUESTED requests can be submitted");
        }
        validateForSubmit(request);
        freezeQuoteFromRequest(request);
        request.setSubmittedAt(Instant.now());
        request.setRejectReason(null);
        transition(request, RequestStatus.PENDING_APPROVAL, requireCurrentUser(), "Submitted for approval");
        return toResponse(request);
    }

    private void validateForSubmit(PromoCampaignRequest request) {
        if (!StringUtils.hasText(request.getDescription())) {
            throw ApiException.badRequest("Description is required");
        }
        if (PromoCampaignAudienceService.isSelectedMode(request.getAudienceMode())) {
            List<Long> selected = PromoCampaignAudienceService.normalizeSelectedIds(request.getTargetUserIds());
            if (selected.isEmpty()) {
                throw ApiException.badRequest("Select at least one person for Pick people audience");
            }
        } else if (AudienceBand.fromCode(request.getAudienceBand()) == AudienceBand.CUSTOM
                && request.getRecipientLimit() == null) {
            throw ApiException.badRequest("recipientLimit is required for CUSTOM audience");
        }
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()));
        for (Channel channel : channels) {
            if (!channelStatus.dispatchReady(channel)) {
                throw ApiException.badRequest(channelStatus.blockerMessage(channel));
            }
        }
        if (channels.contains(Channel.SMS)) {
            SmsOutboundService.SmsPreview sms = smsOutboundService.preview(
                    request.getSmsTemplateShape(), request.getSmsGreeting());
            if (!sms.compatible()) {
                throw ApiException.badRequest(sms.issues().isEmpty()
                        ? "SMS template fields are not compatible with the approved DLT shell"
                        : sms.issues().get(0));
            }
        }
        // Intentionally no image requirement: photos are optional for every campaign kind.
        // Cap is enforced only in uploadImage() (MAX_IMAGES).
    }

    private void freezeQuote(PromoCampaignRequest request, PromoCampaignUpsertRequest body) {
        boolean selected = PromoCampaignAudienceService.isSelectedMode(body.audienceMode());
        Integer recipientLimit = selected
                ? PromoCampaignAudienceService.normalizeSelectedIds(body.targetUserIds()).size()
                : body.recipientLimit();
        if (selected && recipientLimit != null && recipientLimit == 0) {
            recipientLimit = body.recipientLimit();
        }
        PromoCampaignQuoteResponse quote = quoteService.quote(new PromoCampaignQuoteRequest(
                body.channels(),
                selected ? AudienceBand.CUSTOM.code() : body.audienceBand(),
                body.recurrenceCount(),
                body.intervalClass(),
                recipientLimit
        ));
        applyQuote(request, quote);
    }

    private void freezeQuoteFromRequest(PromoCampaignRequest request) {
        PromoCampaignQuoteResponse quote = quoteService.quote(new PromoCampaignQuoteRequest(
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()),
                request.getAudienceBand(),
                request.getRecurrenceCount(),
                request.getIntervalClass().name(),
                request.getRecipientLimit()
        ));
        applyQuote(request, quote);
    }

    private void applyQuote(PromoCampaignRequest request, PromoCampaignQuoteResponse quote) {
        request.setPlatformCostInr(quote.platformCostInr());
        request.setProfitInr(quote.profitInr());
        request.setPlatformFeeInr(quote.platformFeeInr());
        request.setGstInr(quote.gstInr());
        request.setPayableInr(quote.payableInr());
        request.setGstRate(quote.gstRate());
        request.setRateCardVersion(quote.rateCardVersion());
        request.setQuotedAt(Instant.now());
    }

    private PromoCampaignRequest applyFields(PromoCampaignRequest request, PromoCampaignUpsertRequest body) {
        Kind kind;
        try {
            kind = Kind.valueOf(body.kind().trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw ApiException.badRequest(
                    "kind must be STORE_FLAT_DISCOUNT, NEWLY_LAUNCH_PRODUCT, SUPPLIER_PRODUCT, "
                            + "NEW_SUPPLIER, NEW_COMPANY, CATEGORY_ELECTRONICS, CATEGORY_GENERAL, "
                            + "SEASONAL_OFFER, CUSTOM_PROMO, SPECIAL_OFFER, PRODUCT_PROMOTION, "
                            + "STORE_PROMOTION, GENERAL_ANNOUNCEMENT, or FESTIVAL_SEASONAL");
        }
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(body.channels());
        AudienceBand band = AudienceBand.fromCode(body.audienceBand());
        IntervalClass interval = PromoCampaignQuoteService.parseInterval(body.intervalClass());
        request.setKind(kind);
        request.setDescription(body.description().trim());
        request.setChannelsCsv(PromoCampaignQuoteService.channelsCsv(channels));
        request.setAudienceBand(band.code());
        request.setRecurrenceCount(body.recurrenceCount());
        request.setIntervalClass(interval);
        request.setName(trimToNull(body.name()));
        request.setObjective(trimToNull(body.objective()));
        request.setPromotionalTitle(trimToNull(body.promotionalTitle()));
        request.setShortDescription(trimToNull(body.shortDescription()));
        boolean includesSms = channels.contains(Channel.SMS);
        if (includesSms) {
            String shape = SmsOutboundService.normalizeShape(body.smsTemplateShape());
            request.setSmsTemplateShape(shape);
            String productName = body.smsGreeting() == null ? "" : body.smsGreeting().trim();
            SmsOutboundService.SmsPreview sms = smsOutboundService.preview(shape, productName);
            if (!sms.compatible() && Boolean.TRUE.equals(body.submit())) {
                throw ApiException.badRequest(sms.issues().isEmpty()
                        ? "SMS product name is not DLT-compatible"
                        : sms.issues().get(0));
            }
            request.setSmsGreeting(trimToNull(productName));
        } else {
            request.setSmsTemplateShape(null);
            request.setSmsGreeting(null);
        }
        request.setLandingPageUrl(trimToNull(body.landingPageUrl()));
        request.setCtaText(trimToNull(body.ctaText()));
        request.setTimezone(defaultText(body.timezone(), "Asia/Kolkata"));
        request.setStartAt(body.startAt());
        request.setEndAt(body.endAt());
        if (body.startAt() != null && body.endAt() != null && !body.endAt().isAfter(body.startAt())) {
            throw ApiException.badRequest("endAt must be after startAt");
        }
        request.setPriority(body.priority() == null ? 0 : body.priority());
        request.setCouponCode(trimToNull(body.couponCode()));
        request.setDiscountDetails(trimToNull(body.discountDetails()));
        boolean selected = PromoCampaignAudienceService.isSelectedMode(body.audienceMode());
        List<Long> targetIds = selected
                ? PromoCampaignAudienceService.normalizeSelectedIds(body.targetUserIds())
                : List.of();
        if (selected && targetIds.isEmpty() && Boolean.TRUE.equals(body.submit())) {
            throw ApiException.badRequest("Select at least one person when using Pick people");
        }
        request.setAudienceMode(selected ? "SELECTED" : "FILTER");
        request.setTargetUserIds(new ArrayList<>(targetIds));
        if (selected) {
            request.setAudienceBand(AudienceBand.CUSTOM.code());
            request.setRecipientLimit(targetIds.isEmpty() ? body.recipientLimit() : targetIds.size());
            request.setRegistrationSort("ALL");
            request.setRegisteredFrom(null);
            request.setRegisteredTo(null);
            request.setMidJoinDate(null);
            request.setInterestMatchMode("OR");
            request.setAccountTypesCsv("ALL");
            request.setStatesCsv(null);
            request.setCitiesCsv(null);
            request.setCountriesCsv(null);
            request.setInterestIdsCsv(null);
            return request;
        }

        request.setRecipientLimit(body.recipientLimit());
        String sortMode = targetingValue(
                body.registrationSort(),
                "ASCENDING",
                Set.of("NEWEST_FIRST", "OLDEST_FIRST", "ALL", "ASCENDING", "DESCENDING", "MID_FROM_DATE"),
                "registrationSort");
        request.setRegistrationSort(sortMode);
        request.setRegisteredFrom(body.registeredFrom());
        request.setRegisteredTo(body.registeredTo());
        request.setMidJoinDate(body.midJoinDate());
        if (body.registeredFrom() != null && body.registeredTo() != null
                && body.registeredTo().isBefore(body.registeredFrom())) {
            throw ApiException.badRequest("registeredTo must not be before registeredFrom");
        }
        if ("MID_FROM_DATE".equals(sortMode) && body.midJoinDate() == null) {
            throw ApiException.badRequest("midJoinDate is required when registrationSort is MID_FROM_DATE");
        }
        request.setInterestMatchMode(targetingValue(
                body.interestMatchMode(), "OR", Set.of("OR", "AND"), "interestMatchMode"));
        request.setAccountTypesCsv(csv(body.accountTypes(), true));
        request.setStatesCsv(csv(body.states(), false));
        request.setCitiesCsv(csv(body.cities(), false));
        request.setCountriesCsv(csv(body.countries(), false));
        request.setInterestIdsCsv(body.interestIds() == null
                ? null
                : String.join(",", body.interestIds().stream()
                        .filter(Objects::nonNull).distinct().map(String::valueOf).toList()));
        return request;
    }

    private static String targetingValue(
            String raw, String defaultValue, Set<String> allowed, String field
    ) {
        String value = defaultText(raw, defaultValue).toUpperCase(Locale.ROOT);
        if (!allowed.contains(value)) {
            throw ApiException.badRequest(field + " must be one of " + allowed);
        }
        return value;
    }

    private static String csv(List<String> values, boolean uppercase) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<String> cleaned = values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .map(value -> uppercase ? value.toUpperCase(Locale.ROOT) : value)
                .distinct()
                .toList();
        return cleaned.isEmpty() ? null : String.join(",", cleaned);
    }

    private static String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    void transition(PromoCampaignRequest request, RequestStatus to, User actor, String note) {
        RequestStatus from = request.getStatus();
        if (from == to) {
            return;
        }
        request.setStatus(to);
        requestRepository.save(request);
        recordEvent(request, from, to, actor, note);
    }

    void recordEvent(
            PromoCampaignRequest request,
            RequestStatus from,
            RequestStatus to,
            User actor,
            String note
    ) {
        statusEventRepository.save(PromoCampaignStatusEvent.builder()
                .request(request)
                .fromStatus(from)
                .toStatus(to)
                .actor(actor)
                .note(note)
                .build());
    }

    private void expireOpenPayments(PromoCampaignRequest request) {
        for (PromoCampaignPayment payment : paymentRepository.findByRequest_IdOrderByCreatedAtDesc(request.getId())) {
            if (payment.getStatus() == PaymentStatus.CREATED || payment.getStatus() == PaymentStatus.SENT) {
                payment.setStatus(PaymentStatus.CANCELLED);
                paymentRepository.save(payment);
            }
        }
    }

    PromoCampaignRequest requireOwned(UUID id) {
        PromoCampaignRequest request = requestRepository.findByUuid(id)
                .orElseThrow(() -> ApiException.notFound("Campaign request not found"));
        if (!request.getRequester().getId().equals(SecurityUtils.currentUserId())) {
            throw ApiException.forbidden("Not your campaign request");
        }
        return request;
    }

    PromoCampaignRequest requireByUuid(UUID id) {
        return requestRepository.findByUuid(id)
                .orElseThrow(() -> ApiException.notFound("Campaign request not found"));
    }

    User requireCurrentUser() {
        return userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
    }

    PromoCampaignResponse toResponse(PromoCampaignRequest request) {
        List<PromoCampaignImage> images = imageRepository.findByRequest_IdOrderBySortOrderAscIdAsc(request.getId());
        PromoCampaignPayment payment = paymentRepository
                .findFirstByRequest_IdAndStatusInOrderByCreatedAtDesc(
                        request.getId(),
                        List.of(PaymentStatus.SENT, PaymentStatus.CREATED, PaymentStatus.PAID,
                                PaymentStatus.EXPIRED, PaymentStatus.FAILED))
                .orElse(null);
        List<PromoCampaignSchedule> schedules =
                scheduleRepository.findByRequest_IdOrderByWaveIndexAsc(request.getId());
        return PromoCampaignMapper.toResponse(request, images, payment, schedules);
    }

    /** List/history cards — no N+1 image/schedule/payment queries. */
    PromoCampaignResponse toListResponse(PromoCampaignRequest request) {
        return PromoCampaignMapper.toResponse(request, List.of(), null, List.of());
    }
}
