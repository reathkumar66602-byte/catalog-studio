package com.catalogstudio.promocampaign.service;

import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.ZohoCampaignsRecipient;
import com.catalogstudio.email.campaigns.ZohoCampaignsSendService;
import com.catalogstudio.email.campaigns.ZohoCampaignsTemplate;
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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
    private final ZohoCampaignsSendService zohoCampaignsSendService;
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
            ZohoCampaignsSendService zohoCampaignsSendService,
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
        this.zohoCampaignsSendService = zohoCampaignsSendService;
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
        // Prefer seller-chosen startAt so waves fire automatically at the scheduled time.
        // If startAt is missing or already past, lodge from now so paid campaigns still send.
        Instant now = Instant.now();
        Instant chosen = request.getStartAt();
        Instant base = (chosen != null && chosen.isAfter(now)) ? chosen : now;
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
        recoverStuckQueuedWaves();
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

    /**
     * Re-arm waves that were marked RUNNING after Rabbit publish but never produced deliveries.
     * Idempotent delivery-log keys make a second dispatch safe.
     */
    private void recoverStuckQueuedWaves() {
        Instant staleBefore = Instant.now().minus(2, ChronoUnit.MINUTES);
        List<PromoCampaignSchedule> stuck =
                scheduleRepository.findStuckQueued(ScheduleStatus.RUNNING, staleBefore);
        for (PromoCampaignSchedule schedule : stuck) {
            log.warn("Re-arming stuck promo wave {} (was {})", schedule.getUuid(), schedule.getLastError());
            schedule.setStatus(ScheduleStatus.PENDING);
            schedule.setLastError(null);
            schedule.setStartedAt(null);
            schedule.setFinishedAt(null);
            scheduleRepository.save(schedule);
        }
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
            processUserIds(schedule, request, channels, userIds.iterator(), subject, html, text, images, result);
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
        processUserIds(schedule, request, channels, userIds.iterator(), subject, html, text, images, result);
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
            List<PromoCampaignImage> images,
            BatchResult result
    ) {
        List<Long> userIds = new ArrayList<>();
        iterator.forEachRemaining(userIds::add);
        Map<Long, User> usersById = loadUsers(userIds);
        String emailBatchError = sendPromoEmailBatch(schedule, channels, userIds, usersById, subject, html);
        for (Long userId : userIds) {
            User user = usersById.get(userId);
            if (user == null) {
                result.failed++;
                continue;
            }

            PromoCampaignRecipient recipient = upsertRecipient(schedule, request, user);
            int channelOk = 0;
            int channelFail = 0;
            int channelSkip = 0;
            for (Channel channel : channels) {
                String idempotencyKey = schedule.getId() + ":" + user.getId() + ":" + channel.name();
                if (deliveryLogRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
                    channelOk++;
                    continue;
                }
                String skipReason = skipReasonForChannel(channel, user);
                PromoCampaignDeliveryLog.Status deliveryStatus;
                String error = null;
                if (skipReason != null) {
                    // Missing contact for this channel only — still send other channels.
                    channelSkip++;
                    deliveryStatus = PromoCampaignDeliveryLog.Status.SKIPPED;
                    error = skipReason;
                } else {
                    error = channel == Channel.EMAIL
                            ? emailBatchError
                            : sendOnChannel(channel, request, user, subject, html, text, images);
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
                            .sentAt(deliveryStatus == PromoCampaignDeliveryLog.Status.ACCEPTED
                                    ? Instant.now() : null)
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
            } else if (channelFail == 0 && channelSkip > 0) {
                recipient.setStatus(PromoCampaignRecipient.Status.SKIPPED);
            } else {
                recipient.setStatus(PromoCampaignRecipient.Status.FAILED);
                result.failed++;
            }
            recipient.setProcessedAt(Instant.now());
            recipientRepository.save(recipient);
        }
    }

    private Map<Long, User> loadUsers(List<Long> userIds) {
        Map<Long, User> usersById = new HashMap<>();
        for (int i = 0; i < userIds.size(); i += 500) {
            List<Long> chunk = userIds.subList(i, Math.min(i + 500, userIds.size()));
            for (User user : userRepository.findAllById(chunk)) {
                usersById.put(user.getId(), user);
            }
        }
        return usersById;
    }

    private String sendPromoEmailBatch(
            PromoCampaignSchedule schedule,
            List<Channel> channels,
            List<Long> userIds,
            Map<Long, User> usersById,
            String subject,
            String html
    ) {
        if (!channels.contains(Channel.EMAIL)) {
            return null;
        }
        List<ZohoCampaignsRecipient> recipients = new ArrayList<>();
        for (Long userId : userIds) {
            User user = usersById.get(userId);
            if (user == null || !StringUtils.hasText(user.getEmail())) {
                continue;
            }
            String idempotencyKey = schedule.getId() + ":" + user.getId() + ":EMAIL";
            if (deliveryLogRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
                continue;
            }
            recipients.add(new ZohoCampaignsRecipient(
                    user.getEmail(),
                    user.getName(),
                    ZohoCampaignsTemplate.contactFields(user.getEmail(), user.getName(), null)));
        }
        if (recipients.isEmpty()) {
            return null;
        }
        PromoCampaignRequest request = schedule.getRequest();
        return zohoCampaignsSendService.sendBulk(
                "CS promo " + (request == null ? schedule.getUuid() : request.getUuid())
                        + " wave " + schedule.getWaveIndex(),
                subject,
                html,
                recipients);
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
            case EMAIL -> "ZOHO_CAMPAIGNS";
            case WHATSAPP -> "META";
            case SMS -> "MSG91";
        };
    }

    /** Null when the channel can be attempted; otherwise a skip reason (not a hard failure). */
    private static String skipReasonForChannel(Channel channel, User recipient) {
        return switch (channel) {
            case EMAIL -> StringUtils.hasText(recipient.getEmail()) ? null : "No email on file";
            case WHATSAPP, SMS -> StringUtils.hasText(recipient.getMobile()) ? null : "No mobile on file";
        };
    }

    private String sendOnChannel(
            Channel channel,
            PromoCampaignRequest request,
            User recipient,
            String subject,
            String html,
            String text,
            List<PromoCampaignImage> images
    ) {
        return switch (channel) {
            case EMAIL -> mailDispatchService.sendCampaignHtmlOrError(
                    recipient.getEmail(), subject, html, text);
            case WHATSAPP -> {
                String waBody = campaignDescriptionOnly(text);
                if (waBody.length() > 900) {
                    waBody = waBody.substring(0, 900);
                }
                String origin = properties.cors().publicAppOrigin();
                List<String> imageLinks = whatsAppImageLinks(images, origin);
                String pathSuffix = "promo/" + (request.getUuid() == null ? "offer" : request.getUuid());
                yield whatsAppOutboundService.sendPromoOffer(
                        recipient.getMobile(), waBody, imageLinks, pathSuffix);
            }
            case SMS -> {
                // Hot path: use stored DLT shape/greeting only — no heavy validation per recipient.
                String shape = SmsOutboundService.normalizeShape(request.getSmsTemplateShape());
                String greeting = StringUtils.hasText(request.getSmsGreeting())
                        ? request.getSmsGreeting().trim()
                        : campaignDescriptionOnly(text);
                String link = SmsOutboundService.SMS_SHAPE_LINK.equals(shape)
                        ? SmsOutboundService.SMS_WHITELIST_URL
                        : null;
                yield smsOutboundService.sendPromo(recipient.getMobile(), greeting, link, null);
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

    private static List<String> whatsAppImageLinks(List<PromoCampaignImage> images, String origin) {
        if (images == null || images.isEmpty() || !StringUtils.hasText(origin)) {
            return List.of();
        }
        String base = origin.replaceAll("/+$", "");
        List<String> links = new ArrayList<>(WhatsAppOutboundService.PROMO_WHATSAPP_IMAGE_MAX);
        for (PromoCampaignImage image : images) {
            if (image == null || !StringUtils.hasText(image.getStorageKey())) {
                continue;
            }
            links.add(base + "/api/v1/files/" + image.getStorageKey().trim());
            if (links.size() >= WhatsAppOutboundService.PROMO_WHATSAPP_IMAGE_MAX) {
                break;
            }
        }
        return links;
    }

    /** Seller description only — drop trailing image CDN lines used by the email plain-text body. */
    private static String campaignDescriptionOnly(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            return "";
        }
        String[] lines = plainText.split("\\R");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.contains("/api/v1/files/")) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(trimmed);
        }
        return sb.toString().trim();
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
