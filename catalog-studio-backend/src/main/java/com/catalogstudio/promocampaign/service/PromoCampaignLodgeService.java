package com.catalogstudio.promocampaign.service;

import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.promocampaign.entity.PromoCampaignDeliveryLog;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.IntervalClass;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.ScheduleStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignImage;
import com.catalogstudio.promocampaign.entity.PromoCampaignRecipient;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.entity.PromoCampaignSchedule;
import com.catalogstudio.promocampaign.messaging.CampaignWaveBatchPublisher;
import com.catalogstudio.promocampaign.repository.PromoCampaignDeliveryLogRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignImageRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRecipientRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignRequestRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignScheduleRepository;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class PromoCampaignLodgeService {

    private final PromoCampaignScheduleRepository scheduleRepository;
    private final PromoCampaignImageRepository imageRepository;
    private final PromoCampaignRequestRepository requestRepository;
    private final PromoCampaignRecipientRepository recipientRepository;
    private final PromoCampaignDeliveryLogRepository deliveryLogRepository;
    private final UserRepository userRepository;
    private final MailDispatchService mailDispatchService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final SmsOutboundService smsOutboundService;
    private final PromoCampaignChannelStatus channelStatus;
    private final PromoCampaignAudienceService audienceService;
    private final CatalogStudioProperties properties;
    private final PromoCampaignService promoCampaignService;
    private final ObjectProvider<CampaignWaveBatchPublisher> batchPublisher;

    private static final int QUEUE_BATCH_SIZE = 100;

    public PromoCampaignLodgeService(
            PromoCampaignScheduleRepository scheduleRepository,
            PromoCampaignImageRepository imageRepository,
            PromoCampaignRequestRepository requestRepository,
            PromoCampaignRecipientRepository recipientRepository,
            PromoCampaignDeliveryLogRepository deliveryLogRepository,
            UserRepository userRepository,
            MailDispatchService mailDispatchService,
            WhatsAppOutboundService whatsAppOutboundService,
            SmsOutboundService smsOutboundService,
            PromoCampaignChannelStatus channelStatus,
            PromoCampaignAudienceService audienceService,
            CatalogStudioProperties properties,
            @Lazy PromoCampaignService promoCampaignService,
            ObjectProvider<CampaignWaveBatchPublisher> batchPublisher
    ) {
        this.scheduleRepository = scheduleRepository;
        this.imageRepository = imageRepository;
        this.requestRepository = requestRepository;
        this.recipientRepository = recipientRepository;
        this.deliveryLogRepository = deliveryLogRepository;
        this.userRepository = userRepository;
        this.mailDispatchService = mailDispatchService;
        this.whatsAppOutboundService = whatsAppOutboundService;
        this.smsOutboundService = smsOutboundService;
        this.channelStatus = channelStatus;
        this.audienceService = audienceService;
        this.properties = properties;
        this.promoCampaignService = promoCampaignService;
        this.batchPublisher = batchPublisher;
    }

    @Transactional
    public void lodgeAfterPaid(PromoCampaignRequest request) {
        List<PromoCampaignSchedule> existing = scheduleRepository.findByRequest_IdOrderByWaveIndexAsc(request.getId());
        if (!existing.isEmpty()) {
            promoCampaignService.transition(request, RequestStatus.SCHEDULED, null, "Schedules already lodged");
            return;
        }
        Instant base = Instant.now();
        int waves = Math.max(1, request.getRecurrenceCount());
        for (int i = 0; i < waves; i++) {
            Instant runAt = waveRunAt(base, request.getIntervalClass(), i);
            scheduleRepository.save(PromoCampaignSchedule.builder()
                    .request(request)
                    .waveIndex(i)
                    .runAt(runAt)
                    .status(ScheduleStatus.PENDING)
                    .build());
        }
        promoCampaignService.transition(request, RequestStatus.SCHEDULED, null,
                "Lodged " + waves + " wave(s)");
        log.info("Promo campaign {} lodged {} waves", request.getUuid(), waves);
    }

    @Transactional
    public int processDueSchedules(int limit) {
        List<PromoCampaignSchedule> due = scheduleRepository.findDue(ScheduleStatus.PENDING, Instant.now());
        int processed = 0;
        for (PromoCampaignSchedule schedule : due) {
            if (processed >= limit) {
                break;
            }
            dispatchWave(schedule);
            processed++;
        }
        return processed;
    }

    private void dispatchWave(PromoCampaignSchedule schedule) {
        PromoCampaignRequest request = schedule.getRequest();
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()));
        List<Channel> notReady = channels.stream().filter(c -> !channelStatus.dispatchReady(c)).toList();
        if (!notReady.isEmpty()) {
            schedule.setStatus(ScheduleStatus.FAILED);
            schedule.setLastError(channelStatus.blockerMessage(notReady.get(0)));
            schedule.setFinishedAt(Instant.now());
            scheduleRepository.save(schedule);
            return;
        }

        schedule.setStatus(ScheduleStatus.RUNNING);
        schedule.setStartedAt(Instant.now());
        scheduleRepository.save(schedule);
        if (request.getStatus() == RequestStatus.SCHEDULED || request.getStatus() == RequestStatus.PAID) {
            promoCampaignService.transition(request, RequestStatus.RUNNING, null,
                    "Wave " + schedule.getWaveIndex() + " started");
        }

        CampaignWaveBatchPublisher publisher = batchPublisher.getIfAvailable();
        boolean useQueue = publisher != null && publisher.enabled();
        if (useQueue) {
            enqueueWaveBatches(schedule, request, channels, publisher);
            return;
        }

        List<PromoCampaignImage> images =
                imageRepository.findByRequest_IdOrderBySortOrderAscIdAsc(request.getId());
        String subject = subjectFor(request);
        String origin = properties.cors().publicAppOrigin();
        String html = htmlBody(request, images, origin);
        String text = plainBody(request, images, origin);

        BatchResult result = new BatchResult();
        try (Stream<Long> userIds = audienceService.resolveUserIds(
                request, request.getRequester().getId(), channels, 500)) {
            processUserIds(schedule, request, channels, userIds.iterator(), subject, html, text, result);
        }
        finalizeSchedule(schedule, request, result);
    }

    private void enqueueWaveBatches(
            PromoCampaignSchedule schedule,
            PromoCampaignRequest request,
            List<Channel> channels,
            CampaignWaveBatchPublisher publisher
    ) {
        List<Long> buffer = new ArrayList<>(QUEUE_BATCH_SIZE);
        List<Long> ready = null;
        int batchIndex = 0;
        int total = 0;
        try (Stream<Long> userIds = audienceService.resolveUserIds(
                request, request.getRequester().getId(), channels, QUEUE_BATCH_SIZE)) {
            Iterator<Long> iterator = userIds.iterator();
            while (iterator.hasNext()) {
                buffer.add(iterator.next());
                if (buffer.size() >= QUEUE_BATCH_SIZE) {
                    if (ready != null) {
                        publisher.publish(
                                request.getUuid(),
                                schedule.getUuid(),
                                schedule.getWaveIndex(),
                                batchIndex++,
                                false,
                                ready,
                                1);
                        total += ready.size();
                    }
                    ready = List.copyOf(buffer);
                    buffer.clear();
                }
            }
        }
        if (ready == null && buffer.isEmpty()) {
            schedule.setSentCount(0);
            schedule.setFailedCount(0);
            schedule.setFinishedAt(Instant.now());
            schedule.setStatus(ScheduleStatus.COMPLETED);
            scheduleRepository.save(schedule);
            maybeCompleteRequest(request, 0, 0);
            return;
        }
        if (ready != null && !buffer.isEmpty()) {
            publisher.publish(
                    request.getUuid(), schedule.getUuid(), schedule.getWaveIndex(),
                    batchIndex++, false, ready, 1);
            total += ready.size();
            publisher.publish(
                    request.getUuid(), schedule.getUuid(), schedule.getWaveIndex(),
                    batchIndex, true, List.copyOf(buffer), 1);
            total += buffer.size();
        } else if (ready != null) {
            publisher.publish(
                    request.getUuid(), schedule.getUuid(), schedule.getWaveIndex(),
                    batchIndex, true, ready, 1);
            total += ready.size();
        } else {
            publisher.publish(
                    request.getUuid(), schedule.getUuid(), schedule.getWaveIndex(),
                    batchIndex, true, List.copyOf(buffer), 1);
            total += buffer.size();
        }
        schedule.setLastError("queued:" + total);
        scheduleRepository.save(schedule);
        log.info("Promo campaign wave {} queued {} recipients via RabbitMQ", schedule.getUuid(), total);
    }

    /**
     * RabbitMQ worker entry: send one batch of recipients for a running schedule.
     */
    @Transactional
    public void processQueuedBatch(UUID scheduleUuid, List<Long> userIds, boolean finalBatch, int attempt) {
        PromoCampaignSchedule schedule = scheduleRepository.findByUuid(scheduleUuid)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleUuid));
        if (schedule.getStatus() == ScheduleStatus.CANCELLED || schedule.getStatus() == ScheduleStatus.COMPLETED) {
            return;
        }
        PromoCampaignRequest request = schedule.getRequest();
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(
                PromoCampaignQuoteService.channelsFromCsv(request.getChannelsCsv()));
        List<PromoCampaignImage> images =
                imageRepository.findByRequest_IdOrderBySortOrderAscIdAsc(request.getId());
        String subject = subjectFor(request);
        String origin = properties.cors().publicAppOrigin();
        String html = htmlBody(request, images, origin);
        String text = plainBody(request, images, origin);

        BatchResult result = new BatchResult();
        result.sent = schedule.getSentCount();
        result.failed = schedule.getFailedCount();
        processUserIds(schedule, request, channels, userIds.iterator(), subject, html, text, result);
        schedule.setSentCount(result.sent);
        schedule.setFailedCount(result.failed);
        if (result.lastError != null) {
            schedule.setLastError(result.lastError);
        }
        scheduleRepository.save(schedule);

        if (finalBatch) {
            finalizeSchedule(schedule, request, result);
        }
    }

    private void processUserIds(
            PromoCampaignSchedule schedule,
            PromoCampaignRequest request,
            List<Channel> channels,
            Iterator<Long> iterator,
            String subject,
            String html,
            String text,
            BatchResult result
    ) {
        while (iterator.hasNext()) {
            Long userId = iterator.next();
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) {
                result.failed++;
                continue;
            }

            PromoCampaignRecipient recipient = upsertRecipient(schedule, request, user);
            int channelOk = 0;
            int channelFail = 0;
            for (Channel channel : channels) {
                String idempotencyKey = schedule.getId() + ":" + user.getId() + ":" + channel.name();
                if (deliveryLogRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
                    channelOk++;
                    continue;
                }
                String error = sendOnChannel(channel, user, subject, html, text);
                PromoCampaignDeliveryLog.Status deliveryStatus;
                if (error == null) {
                    channelOk++;
                    deliveryStatus = PromoCampaignDeliveryLog.Status.ACCEPTED;
                } else {
                    channelFail++;
                    deliveryStatus = PromoCampaignDeliveryLog.Status.FAILED;
                    result.lastError = channel.name() + ": " + error;
                    log.warn("Promo wave {} {} failed for {}: {}",
                            schedule.getUuid(), channel, user.getId(), error);
                }
                try {
                    deliveryLogRepository.save(PromoCampaignDeliveryLog.builder()
                            .recipient(recipient)
                            .channel(channel)
                            .status(deliveryStatus)
                            .provider(providerName(channel))
                            .errorMessage(error)
                            .attemptCount(1)
                            .idempotencyKey(idempotencyKey)
                            .sentAt(error == null ? Instant.now() : null)
                            .build());
                } catch (DataIntegrityViolationException dup) {
                    channelOk++;
                }
            }

            if (channelOk > 0 && channelFail == 0) {
                recipient.setStatus(PromoCampaignRecipient.Status.SENT);
                result.sent++;
            } else if (channelOk > 0) {
                recipient.setStatus(PromoCampaignRecipient.Status.PARTIAL);
                result.partial++;
                result.sent++;
            } else {
                recipient.setStatus(PromoCampaignRecipient.Status.FAILED);
                result.failed++;
            }
            recipient.setProcessedAt(Instant.now());
            recipientRepository.save(recipient);
        }
    }

    private void finalizeSchedule(PromoCampaignSchedule schedule, PromoCampaignRequest request, BatchResult result) {
        schedule.setSentCount(result.sent);
        schedule.setFailedCount(result.failed);
        schedule.setLastError(result.lastError);
        schedule.setFinishedAt(Instant.now());
        schedule.setStatus(result.failed > 0 && result.sent == 0 ? ScheduleStatus.FAILED : ScheduleStatus.COMPLETED);
        scheduleRepository.save(schedule);
        maybeCompleteRequest(request, result.sent, result.failed);
    }

    private void maybeCompleteRequest(PromoCampaignRequest request, int sent, int failed) {
        boolean anyOpen = scheduleRepository.findByRequest_IdOrderByWaveIndexAsc(request.getId()).stream()
                .anyMatch(s -> s.getStatus() == ScheduleStatus.PENDING || s.getStatus() == ScheduleStatus.RUNNING);
        if (!anyOpen) {
            RequestStatus finalStatus = failed > 0 && sent == 0
                    ? RequestStatus.FAILED
                    : RequestStatus.COMPLETED;
            promoCampaignService.transition(request, finalStatus, null,
                    "All waves finished · sent=" + sent + " failed=" + failed);
        }
        requestRepository.save(request);
    }

    private static final class BatchResult {
        int sent;
        int failed;
        int partial;
        String lastError;
    }

    private PromoCampaignRecipient upsertRecipient(
            PromoCampaignSchedule schedule, PromoCampaignRequest request, User user
    ) {
        return recipientRepository
                .findBySchedule_IdAndUser_Id(schedule.getId(), user.getId())
                .orElseGet(() -> recipientRepository.save(PromoCampaignRecipient.builder()
                        .request(request)
                        .schedule(schedule)
                        .user(user)
                        .emailSnapshot(user.getEmail())
                        .mobileSnapshot(user.getMobile())
                        .selectionReason("audience_filter")
                        .status(PromoCampaignRecipient.Status.CLAIMED)
                        .claimedAt(Instant.now())
                        .claimedBy("dispatch-job")
                        .build()));
    }

    private static String providerName(Channel channel) {
        return switch (channel) {
            case EMAIL -> "ZEPTO_OR_SMTP";
            case WHATSAPP -> "META";
            case SMS -> "MSG91";
        };
    }

    private String sendOnChannel(
            Channel channel, User recipient, String subject, String html, String text
    ) {
        return switch (channel) {
            case EMAIL -> {
                if (!StringUtils.hasText(recipient.getEmail())) {
                    yield "User has no email";
                }
                yield mailDispatchService.sendCampaignHtmlOrError(
                        recipient.getEmail(), subject, html, text);
            }
            case WHATSAPP -> {
                if (!StringUtils.hasText(recipient.getMobile())) {
                    yield "User has no mobile number";
                }
                // Any promo kind → Meta {{1}} (dynamic body). Template name from env/DB.
                String waBody = text == null ? "" : text.replace('\n', ' ').trim();
                if (waBody.length() > 900) {
                    waBody = waBody.substring(0, 900);
                }
                yield whatsAppOutboundService.sendText(recipient.getMobile(), waBody);
            }
            case SMS -> {
                if (!StringUtils.hasText(recipient.getMobile())) {
                    yield "User has no mobile number";
                }
                // SMS: seller message body (landing URL already embedded in text when present).
                String smsContent = text == null ? "" : text.replace('\n', ' ').trim();
                if (smsContent.length() > 900) {
                    smsContent = smsContent.substring(0, 900);
                }
                yield smsOutboundService.sendPromo(recipient.getMobile(), smsContent, null, null);
            }
        };
    }

    private static Instant waveRunAt(Instant base, IntervalClass interval, int waveIndex) {
        if (waveIndex <= 0) {
            return switch (interval) {
                case NEXT_DAY -> base.plus(1, ChronoUnit.DAYS);
                case PLUS_10_DAYS -> base.plus(10, ChronoUnit.DAYS);
                default -> base;
            };
        }
        return switch (interval) {
            case SAME_DAY, NEXT_DAY -> base.plus(waveIndex, ChronoUnit.DAYS);
            case PLUS_10_DAYS -> base.plus(10L * (waveIndex + 1L), ChronoUnit.DAYS);
            case MONTHLY -> base.plus(30L * waveIndex, ChronoUnit.DAYS);
            case QUARTERLY -> base.plus(90L * waveIndex, ChronoUnit.DAYS);
            case HALF_YEARLY -> base.plus(182L * waveIndex, ChronoUnit.DAYS);
            case YEARLY -> base.plus(365L * waveIndex, ChronoUnit.DAYS);
        };
    }

    private static String subjectFor(PromoCampaignRequest request) {
        return switch (request.getKind()) {
            case STORE_FLAT_DISCOUNT -> "Special offer from a Catalog Studio seller";
            case NEWLY_LAUNCH_PRODUCT -> "New product launch on Catalog Studio";
            case SUPPLIER_PRODUCT -> "Supplier product promo on Catalog Studio";
            case NEW_SUPPLIER -> "New supplier joined Catalog Studio";
            case NEW_COMPANY -> "New company on Catalog Studio";
            case CATEGORY_ELECTRONICS -> "Electronics promo on Catalog Studio";
            case CATEGORY_GENERAL -> "Category promo on Catalog Studio";
            case SEASONAL_OFFER -> "Seasonal offer on Catalog Studio";
            case CUSTOM_PROMO -> "Catalog Studio promotion";
            case SPECIAL_OFFER -> "A special offer on Catalog Studio";
            case PRODUCT_PROMOTION -> "Featured product on Catalog Studio";
            case STORE_PROMOTION -> "Featured store on Catalog Studio";
            case GENERAL_ANNOUNCEMENT -> "Catalog Studio announcement";
            case FESTIVAL_SEASONAL -> "Festival offer on Catalog Studio";
        };
    }

    private static String plainBody(PromoCampaignRequest request, List<PromoCampaignImage> images, String origin) {
        StringBuilder sb = new StringBuilder();
        sb.append(request.getDescription() == null ? "" : request.getDescription().trim());
        if (images != null && !images.isEmpty()) {
            String base = origin == null ? "" : origin.replaceAll("/+$", "");
            sb.append("\n");
            for (PromoCampaignImage image : images) {
                sb.append("\n").append(base).append("/api/v1/files/").append(image.getStorageKey());
            }
        }
        return sb.toString();
    }

    private static String htmlBody(PromoCampaignRequest request, List<PromoCampaignImage> images, String origin) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div style=\"font-family:Arial,sans-serif;line-height:1.5\">");
        sb.append("<p>").append(escape(request.getDescription()).replace("\n", "<br/>")).append("</p>");
        if (images != null && !images.isEmpty()) {
            String base = origin == null ? "" : origin.replaceAll("/+$", "");
            sb.append("<div style=\"margin-top:16px\">");
            for (PromoCampaignImage image : images) {
                String url = base + "/api/v1/files/" + image.getStorageKey();
                sb.append("<p><img src=\"").append(escape(url))
                        .append("\" alt=\"Product\" style=\"max-width:320px;height:auto;border-radius:8px\"/></p>");
            }
            sb.append("</div>");
        }
        sb.append("<p style=\"color:#666;font-size:12px;margin-top:24px\">Catalog Studio promoted campaign</p>");
        sb.append("</div>");
        return sb.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
