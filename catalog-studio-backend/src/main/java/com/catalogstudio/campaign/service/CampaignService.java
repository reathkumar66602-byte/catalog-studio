package com.catalogstudio.campaign.service;

import com.catalogstudio.campaign.dto.CampaignRunResponse;
import com.catalogstudio.campaign.dto.CampaignTriggerRequest;
import com.catalogstudio.campaign.dto.NotificationTemplateResponse;
import com.catalogstudio.campaign.dto.NotificationTemplateUpdateRequest;
import com.catalogstudio.campaign.entity.CampaignRun;
import com.catalogstudio.campaign.entity.CampaignRun.DeliveryChannel;
import com.catalogstudio.campaign.entity.CampaignRun.RunStatus;
import com.catalogstudio.campaign.entity.CampaignRunItem;
import com.catalogstudio.campaign.entity.CampaignRunItem.ItemStatus;
import com.catalogstudio.campaign.entity.NotificationTemplate;
import com.catalogstudio.campaign.entity.NotificationTemplate.CampaignType;
import com.catalogstudio.campaign.entity.NotificationTemplate.Channel;
import com.catalogstudio.campaign.repository.CampaignRunItemRepository;
import com.catalogstudio.campaign.repository.CampaignRunRepository;
import com.catalogstudio.campaign.repository.NotificationTemplateRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.ZohoCampaignsRecipient;
import com.catalogstudio.email.campaigns.ZohoCampaignsSendService;
import com.catalogstudio.email.campaigns.ZohoCampaignsTemplate;
import com.catalogstudio.email.service.EmailTemplateRenderer;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.subscription.entity.BillingPromoCode;
import com.catalogstudio.subscription.entity.Subscription;
import com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus;
import com.catalogstudio.subscription.repository.BillingPromoCodeRepository;
import com.catalogstudio.subscription.repository.SubscriptionRepository;
import com.catalogstudio.tips.entity.TipVideo;
import com.catalogstudio.tips.service.TipVideoService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class CampaignService {

    private static final Set<Long> EXPIRING_DAYS = Set.of(0L, 1L, 3L, 4L, 5L);

    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingPromoCodeRepository promoCodeRepository;
    private final NotificationTemplateRepository templateRepository;
    private final CampaignRunRepository runRepository;
    private final CampaignRunItemRepository itemRepository;
    private final MailDispatchService mailDispatchService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final TipVideoService tipVideoService;
    private final CatalogStudioProperties properties;
    private final ZohoCampaignsSendService zohoCampaignsSendService;
    private final PlatformTransactionManager transactionManager;

    @Transactional(readOnly = true)
    public List<NotificationTemplateResponse> templates() {
        return templateRepository.findAllByOrderByCampaignTypeAscChannelAsc().stream()
                .map(this::toTemplateResponse)
                .toList();
    }

    @Transactional
    public NotificationTemplateResponse updateTemplate(UUID id, NotificationTemplateUpdateRequest request) {
        NotificationTemplate template = templateRepository.findByUuid(id)
                .orElseThrow(() -> ApiException.notFound("Campaign template not found"));
        template.setName(request.name().trim());
        template.setSubject(request.subject());
        template.setBodyText(request.bodyText());
        template.setBodyHtml(request.bodyHtml());
        if (request.providerTemplateName() != null) {
            template.setProviderTemplateName(blankToNull(request.providerTemplateName()));
        }
        if (request.templateLanguage() != null && StringUtils.hasText(request.templateLanguage())) {
            template.setTemplateLanguage(request.templateLanguage().trim());
        }
        if (request.variables() != null) {
            template.setVariablesJson(request.variables());
        }
        if (request.enabled() != null) {
            template.setEnabled(request.enabled());
        }
        return toTemplateResponse(template);
    }

    private NotificationTemplateResponse toTemplateResponse(NotificationTemplate t) {
        return new NotificationTemplateResponse(
                t.getUuid(),
                t.getSlug(),
                t.getName(),
                t.getChannel().name(),
                t.getCampaignType().name(),
                t.getSubject(),
                t.getBodyText(),
                t.getBodyHtml(),
                t.getProviderTemplateName(),
                t.getTemplateLanguage(),
                t.getVariablesJson(),
                t.isEnabled(),
                t.getUpdatedAt());
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Transactional(readOnly = true)
    public List<CampaignRunResponse> recentRuns() {
        return runRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> capabilities() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("whatsappConfigured", whatsAppOutboundService.configured());
        map.put("whatsappMessage", whatsAppOutboundService.capabilityMessage());
        map.put("emailEnabled", properties.mail() == null || properties.mail().enabled());
        map.put("zohoCampaignsConfigured", zohoCampaignsSendService.configured());
        map.put("zohoCampaignsMessage", zohoCampaignsSendService.capabilityMessage());
        return map;
    }

    @Transactional
    public CampaignRunResponse trigger(CampaignTriggerRequest request) {
        User actor = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
        if (!actor.isStaff()) {
            throw ApiException.forbidden("Only admin or super admin can trigger campaigns");
        }
        CampaignType type = parseType(request.campaignType());
        DeliveryChannel channel = parseChannel(request.channel());
        String promo = StringUtils.hasText(request.promoCode()) ? request.promoCode().trim().toUpperCase(Locale.ROOT) : null;
        if (promo != null) {
            BillingPromoCode code = promoCodeRepository.findByCodeIgnoreCase(promo)
                    .orElseThrow(() -> ApiException.badRequest("Promo code not found"));
            if (!"ACTIVE".equalsIgnoreCase(code.getStatus())) {
                throw ApiException.badRequest("Promo code is not active");
            }
        }

        TipVideo tipVideo = null;
        if (request.tipVideoId() != null) {
            tipVideo = tipVideoService.requireByUuid(request.tipVideoId());
        }

        List<User> audience = selectAudience(type, request.maxPriorSends());
        CampaignRun run = runRepository.save(CampaignRun.builder()
                .campaignType(type)
                .channel(channel)
                .promoCode(promo)
                .maxPriorSends(request.maxPriorSends())
                .triggeredBy(actor)
                .status(RunStatus.PENDING)
                .totalRecipients(audience.size())
                .notes(request.notes())
                .tipVideo(tipVideo)
                .build());

        List<CampaignRunItem> items = new ArrayList<>();
        for (User user : audience) {
            items.add(CampaignRunItem.builder()
                    .campaignRun(run)
                    .user(user)
                    .email(user.getEmail())
                    .mobile(user.getMobile())
                    .status(ItemStatus.PENDING)
                    .build());
        }
        itemRepository.saveAll(items);
        log.info("Campaign {} queued by {} for {} recipients channel={}",
                type, actor.getEmail(), audience.size(), channel);
        return toResponse(run);
    }

    @Transactional
    public int processPendingBatch(int limit) {
        List<CampaignRunItem> pending = itemRepository.findByStatusOrderByIdAsc(
                ItemStatus.PENDING, PageRequest.of(0, Math.max(1, Math.min(limit, 100))));
        if (pending.isEmpty()) {
            return 0;
        }
        int processed = 0;
        Set<Long> runIds = new HashSet<>();
        Set<Long> pausedRuns = new HashSet<>();
        for (CampaignRunItem item : pending) {
            CampaignRun run = item.getCampaignRun();
            if (run.getStatus() == RunStatus.PAUSED || run.getStatus() == RunStatus.FAILED) {
                continue;
            }
            if (pausedRuns.contains(run.getId())) {
                continue;
            }
            if (run.getStatus() == RunStatus.PENDING) {
                run.setStatus(RunStatus.RUNNING);
                run.setStartedAt(java.time.Instant.now());
            }
            if (emailHandledByCampaigns(run) && run.getChannel() == DeliveryChannel.EMAIL) {
                continue;
            }
            if (emailHandledByCampaigns(run)
                    && run.getChannel() == DeliveryChannel.BOTH
                    && !"EMAIL_OK".equals(item.getErrorMessage())
                    && !StringUtils.hasText(item.getErrorMessage())) {
                continue;
            }
            boolean pausedForBilling = processItem(item, run);
            runIds.add(run.getId());
            if (pausedForBilling) {
                pausedRuns.add(run.getId());
                continue;
            }
            processed++;
        }
        for (Long runId : runIds) {
            if (!pausedRuns.contains(runId)) {
                finalizeRunIfComplete(runId);
            }
        }
        return processed;
    }

    /**
     * Sends queued campaign email through Zoho Campaigns outside the WhatsApp batch transaction.
     * The provider call can take minutes for a large audience, so run status is saved after Zoho returns.
     */
    public int dispatchPendingEmailRunsViaCampaigns() {
        List<Long> runIds = itemRepository.findPendingRunIds();
        if (runIds.isEmpty()) {
            return 0;
        }
        int processed = 0;
        for (Long runId : runIds) {
            CampaignRun run = runRepository.findById(runId).orElse(null);
            if (run == null || run.getStatus() == RunStatus.PAUSED || run.getStatus() == RunStatus.FAILED) {
                continue;
            }
            if (run.getChannel() != DeliveryChannel.EMAIL && run.getChannel() != DeliveryChannel.BOTH) {
                continue;
            }
            processed += sendRunEmailsViaCampaigns(run);
            if (!emailHandledByCampaigns(run) || run.getChannel() == DeliveryChannel.EMAIL) {
                finalizeRunIfComplete(run.getId());
            }
        }
        return processed;
    }

    private boolean emailHandledByCampaigns(CampaignRun run) {
        return zohoCampaignsSendService.configured()
                && (run.getChannel() == DeliveryChannel.EMAIL || run.getChannel() == DeliveryChannel.BOTH);
    }

    private int sendRunEmailsViaCampaigns(CampaignRun run) {
        List<CampaignRunItem> pending = itemRepository.findWithUserByCampaignRunIdAndStatus(
                run.getId(), ItemStatus.PENDING);
        if (pending.isEmpty()) {
            return 0;
        }
        if (run.getStatus() == RunStatus.PENDING) {
            run.setStatus(RunStatus.RUNNING);
            run.setStartedAt(java.time.Instant.now());
        }
        NotificationTemplate template = templateRepository
                .findFirstByCampaignTypeAndChannelAndEnabledTrue(run.getCampaignType(), Channel.EMAIL)
                .orElse(null);
        if (template == null) {
            for (CampaignRunItem item : pending) {
                markSkipped(item, run, "Email template missing for " + run.getCampaignType());
            }
            saveCampaignState(run, pending);
            return pending.size();
        }
        if (properties.mail() != null && !properties.mail().enabled()) {
            for (CampaignRunItem item : pending) {
                markSkipped(item, run, "Email sending is disabled");
            }
            saveCampaignState(run, pending);
            return pending.size();
        }
        if (!zohoCampaignsSendService.configured()) {
            pauseRun(run, ZohoCampaignsSendService.NOT_CONFIGURED);
            saveCampaignState(run, pending);
            return 0;
        }

        User sampleUser = pending.stream()
                .map(CampaignRunItem::getUser)
                .filter(u -> u != null)
                .findFirst()
                .orElse(null);
        if (sampleUser == null) {
            for (CampaignRunItem item : pending) {
                markSkipped(item, run, "User deactivated");
            }
            saveCampaignState(run, pending);
            return pending.size();
        }
        Set<Long> userIds = new HashSet<>();
        for (CampaignRunItem item : pending) {
            if (item.getUser() != null && item.getUser().getId() != null) {
                userIds.add(item.getUser().getId());
            }
        }
        Map<Long, Subscription> latestSubs = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (Subscription s : subscriptionRepository.findLatestForUsers(userIds)) {
                if (s.getUser() != null && s.getUser().getId() != null) {
                    latestSubs.putIfAbsent(s.getUser().getId(), s);
                }
            }
        }

        Map<String, String> shared = buildVariables(sampleUser, run, latestSubs.get(sampleUser.getId()));
        String subject = ZohoCampaignsTemplate.toMergeHtml(nullToEmpty(template.getSubject()), shared);
        String html = ZohoCampaignsTemplate.toMergeHtml(
                StringUtils.hasText(template.getBodyHtml()) ? template.getBodyHtml() : template.getBodyText(),
                shared);

        List<ZohoCampaignsRecipient> recipients = new ArrayList<>();
        List<CampaignRunItem> sendable = new ArrayList<>();
        int processed = 0;
        for (CampaignRunItem item : pending) {
            User user = item.getUser();
            if (user == null || user.getStatus() == User.UserStatus.DISABLED) {
                markSkipped(item, run, "User deactivated");
                processed++;
                continue;
            }
            if (!StringUtils.hasText(user.getEmail())) {
                if (run.getChannel() == DeliveryChannel.EMAIL) {
                    markSkipped(item, run, "User has no email");
                    processed++;
                }
                continue;
            }
            Map<String, String> vars = buildVariables(user, run, latestSubs.get(user.getId()));
            recipients.add(new ZohoCampaignsRecipient(
                    user.getEmail().trim(),
                    user.getName(),
                    ZohoCampaignsTemplate.contactFields(user.getEmail(), user.getName(), vars)));
            sendable.add(item);
        }
        if (sendable.isEmpty()) {
            saveCampaignState(run, pending);
            return processed;
        }
        saveCampaignState(run, pending);
        var send = zohoCampaignsSendService.sendBulkResult(
                "CS " + run.getCampaignType().name() + " " + run.getUuid(),
                subject,
                html,
                recipients);
        String error = send.error();
        if (send.ok()) {
            run.setZohoListKey(send.listKey());
            run.setZohoCampaignKey(send.campaignKey());
        }
        if (error != null && CampaignBillingErrors.isBillingOrQuotaError(error)) {
            pauseRun(run, error);
            saveCampaignState(run, sendable);
            return processed;
        }
        if (error != null && error.equals(ZohoCampaignsSendService.NOT_CONFIGURED)) {
            pauseRun(run, error);
            saveCampaignState(run, sendable);
            return processed;
        }
        for (CampaignRunItem item : sendable) {
            if (error == null) {
                if (run.getChannel() == DeliveryChannel.EMAIL) {
                    item.setStatus(ItemStatus.SENT);
                    item.setSentAt(java.time.Instant.now());
                    item.setErrorMessage(null);
                    run.setSentCount(run.getSentCount() + 1);
                } else {
                    item.setErrorMessage("EMAIL_OK");
                }
            } else if (run.getChannel() == DeliveryChannel.EMAIL) {
                item.setStatus(ItemStatus.FAILED);
                item.setErrorMessage(error);
                run.setFailedCount(run.getFailedCount() + 1);
            } else {
                item.setErrorMessage(error);
            }
            processed++;
        }
        saveCampaignState(run, sendable);
        return processed;
    }

    private void saveCampaignState(CampaignRun run, List<CampaignRunItem> items) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            runRepository.save(run);
            if (items != null && !items.isEmpty()) {
                itemRepository.saveAll(items);
            }
        });
    }

    /**
     * @return true when the run was paused for billing/quota and this item was left PENDING
     */
    private boolean processItem(CampaignRunItem item, CampaignRun run) {
        User user = item.getUser();
        if (user == null || user.getStatus() == User.UserStatus.DISABLED) {
            markSkipped(item, run, "User deactivated");
            return false;
        }
        Map<String, String> vars = buildVariables(user, run);
        DeliveryChannel channel = run.getChannel();
        boolean emailWanted = channel == DeliveryChannel.EMAIL || channel == DeliveryChannel.BOTH;
        boolean waWanted = channel == DeliveryChannel.WHATSAPP || channel == DeliveryChannel.BOTH;

        boolean anySent = false;
        String lastSkip = null;
        String lastError = null;

        if (emailWanted && emailHandledByCampaigns(run)) {
            if ("EMAIL_OK".equals(item.getErrorMessage())) {
                anySent = true;
            } else if (StringUtils.hasText(item.getErrorMessage())
                    && !"EMAIL_OK".equals(item.getErrorMessage())
                    && run.getChannel() == DeliveryChannel.BOTH) {
                lastError = item.getErrorMessage();
            } else if (!StringUtils.hasText(user.getEmail()) && run.getChannel() == DeliveryChannel.BOTH) {
                lastSkip = "User has no email";
            }
        } else if (emailWanted) {
            String emailResult = sendEmail(run.getCampaignType(), user, vars);
            if (emailResult == null) {
                anySent = true;
            } else if (emailResult.startsWith("ERROR:")) {
                lastError = emailResult.substring(6);
            } else {
                lastSkip = emailResult;
            }
        }
        if (waWanted) {
            String waResult = sendWhatsApp(run.getCampaignType(), user, vars);
            if (waResult == null) {
                anySent = true;
            } else if (waResult.startsWith("ERROR:")) {
                lastError = waResult.substring(6);
            } else {
                lastSkip = waResult;
            }
        }

        if (lastError != null && CampaignBillingErrors.isBillingOrQuotaError(lastError)) {
            if (anySent) {
                // Partial success (e.g. email ok, WhatsApp out of credit) — keep progress, pause rest.
                item.setStatus(ItemStatus.SENT);
                item.setSentAt(java.time.Instant.now());
                item.setErrorMessage(lastError);
                run.setSentCount(run.getSentCount() + 1);
            } else {
                // Leave PENDING so Resume retries the same recipient after top-up.
                item.setErrorMessage(lastError);
            }
            pauseRun(run, lastError);
            return true;
        }

        if (anySent) {
            item.setStatus(ItemStatus.SENT);
            item.setSentAt(java.time.Instant.now());
            item.setErrorMessage(null);
            run.setSentCount(run.getSentCount() + 1);
        } else if (lastError != null) {
            item.setStatus(ItemStatus.FAILED);
            item.setErrorMessage(lastError);
            run.setFailedCount(run.getFailedCount() + 1);
        } else {
            markSkipped(item, run, lastSkip == null ? "Nothing to send" : lastSkip);
        }
        return false;
    }

    private void pauseRun(CampaignRun run, String reason) {
        run.setStatus(RunStatus.PAUSED);
        run.setPauseReason(reason);
        run.setFinishedAt(null);
        log.warn("Campaign run {} paused for billing/quota: {}", run.getUuid(), reason);
    }

    @Transactional
    public CampaignRunResponse resume(UUID runId) {
        requireStaff();
        CampaignRun run = runRepository.findByUuid(runId)
                .orElseThrow(() -> ApiException.notFound("Campaign run not found"));
        if (run.getStatus() != RunStatus.PAUSED) {
            throw ApiException.badRequest("Only paused campaigns can be resumed");
        }
        long pending = itemRepository.countByCampaignRunIdAndStatus(run.getId(), ItemStatus.PENDING);
        if (pending == 0) {
            finalizeRunIfComplete(run.getId());
            return toResponse(runRepository.findById(run.getId()).orElse(run));
        }
        run.setStatus(RunStatus.RUNNING);
        run.setPauseReason(null);
        run.setFinishedAt(null);
        if (run.getStartedAt() == null) {
            run.setStartedAt(java.time.Instant.now());
        }
        log.info("Campaign run {} resumed ({} pending)", run.getUuid(), pending);
        return toResponse(run);
    }

    @Transactional
    public CampaignRunResponse retryFailed(UUID runId) {
        requireStaff();
        CampaignRun run = runRepository.findByUuid(runId)
                .orElseThrow(() -> ApiException.notFound("Campaign run not found"));
        List<CampaignRunItem> failed = itemRepository.findByCampaignRunIdAndStatus(
                run.getId(), ItemStatus.FAILED);
        if (failed.isEmpty()) {
            throw ApiException.badRequest("No failed recipients to retry");
        }
        for (CampaignRunItem item : failed) {
            item.setStatus(ItemStatus.PENDING);
            item.setErrorMessage(null);
            item.setSkipReason(null);
            item.setSentAt(null);
        }
        run.setFailedCount(Math.max(0, run.getFailedCount() - failed.size()));
        run.setStatus(RunStatus.RUNNING);
        run.setPauseReason(null);
        run.setFinishedAt(null);
        if (run.getStartedAt() == null) {
            run.setStartedAt(java.time.Instant.now());
        }
        log.info("Campaign run {} retrying {} failed recipients", run.getUuid(), failed.size());
        return toResponse(run);
    }

    private void requireStaff() {
        User actor = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
        if (!actor.isStaff()) {
            throw ApiException.forbidden("Only admin or super admin can manage campaigns");
        }
    }

    private void markSkipped(CampaignRunItem item, CampaignRun run, String reason) {
        item.setStatus(ItemStatus.SKIPPED);
        item.setSkipReason(reason);
        run.setSkippedCount(run.getSkippedCount() + 1);
    }

    private String sendEmail(CampaignType type, User user, Map<String, String> vars) {
        if (!StringUtils.hasText(user.getEmail())) {
            return "User has no email";
        }
        if (properties.mail() != null && !properties.mail().enabled()) {
            return "Email sending is disabled";
        }
        NotificationTemplate template = templateRepository
                .findFirstByCampaignTypeAndChannelAndEnabledTrue(type, Channel.EMAIL)
                .orElse(null);
        if (template == null) {
            return "Email template missing for " + type;
        }
        try {
            String subject = EmailTemplateRenderer.render(nullToEmpty(template.getSubject()), vars);
            String html = EmailTemplateRenderer.render(
                    StringUtils.hasText(template.getBodyHtml()) ? template.getBodyHtml() : template.getBodyText(),
                    vars);
            String text = EmailTemplateRenderer.render(template.getBodyText(), vars);
            String error = mailDispatchService.sendCampaignHtmlOrError(
                    user.getEmail().trim(), subject, html, text);
            return error == null ? null : "ERROR:" + error;
        } catch (Exception ex) {
            log.warn("Campaign email failed for {}: {}", user.getEmail(), ex.toString());
            return "ERROR:" + ex.getMessage();
        }
    }

    private String sendWhatsApp(CampaignType type, User user, Map<String, String> vars) {
        if (!StringUtils.hasText(user.getMobile())) {
            return "User has no mobile number";
        }
        if (!whatsAppOutboundService.configured()) {
            return "WhatsApp API not configured";
        }
        NotificationTemplate template = templateRepository
                .findFirstByCampaignTypeAndChannelAndEnabledTrue(type, Channel.WHATSAPP)
                .orElse(null);
        if (template == null) {
            return "WhatsApp template missing for " + type;
        }
        // Dynamic Meta/Zoho: provider_template_name + language from DB; body params ordered.
        // One listed variable → that value is {{1}}. Multiple → full rendered body_text is {{1}}
        // (Meta marketing templates usually expose a single body variable).
        List<String> bodyParams = new ArrayList<>();
        List<String> declared = template.getVariablesJson();
        if (declared != null && declared.size() == 1 && StringUtils.hasText(declared.get(0))) {
            String key = declared.get(0).trim();
            bodyParams.add(EmailTemplateRenderer.render("{{" + key + "}}", vars).trim());
        } else {
            bodyParams.add(EmailTemplateRenderer.render(template.getBodyText(), vars).trim());
        }
        String fail = whatsAppOutboundService.sendTemplate(
                user.getMobile(),
                new com.catalogstudio.campaign.dto.WhatsAppTemplateSend(
                        template.getProviderTemplateName(),
                        template.getTemplateLanguage(),
                        bodyParams));
        if (fail == null) {
            return null;
        }
        if (fail.contains("failed") || fail.contains("HTTP")) {
            return "ERROR:" + fail;
        }
        return fail;
    }

    private Map<String, String> buildVariables(User user, CampaignRun run) {
        Subscription sub = subscriptionRepository.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
        return buildVariables(user, run, sub);
    }

    private Map<String, String> buildVariables(User user, CampaignRun run, Subscription sub) {
        Map<String, String> vars = new HashMap<>();
        vars.put("name", StringUtils.hasText(user.getName()) ? user.getName().trim() : "there");
        vars.put("email", nullToEmpty(user.getEmail()));
        vars.put("appName", "Catalog Studio");
        String origin = properties.cors() == null ? "https://catalogstudio.in" : properties.cors().publicAppOrigin();
        vars.put("loginLink", origin + "/subscription");
        TipVideo tip = run.getTipVideo();
        if (tip != null) {
            vars.put("tipVideoTitle", nullToEmpty(tip.getTitle()));
            vars.put("tipVideoLink", origin + "/tips");
        } else {
            vars.put("tipVideoTitle", "E-commerce Tips");
            vars.put("tipVideoLink", origin + "/tips");
        }
        vars.put("promoCode", nullToEmpty(run.getPromoCode()));
        if (StringUtils.hasText(run.getPromoCode())) {
            vars.put("promoLine", "Use promo code " + run.getPromoCode() + " at checkout. ");
        } else {
            vars.put("promoLine", "");
        }
        if (sub != null) {
            vars.put("plan", sub.getPlan() == null ? "" : sub.getPlan().getName());
            vars.put("endDate", sub.getEndDate() == null ? "" : sub.getEndDate().toString());
            if (sub.getEndDate() != null) {
                long days = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), sub.getEndDate()));
                vars.put("daysLeft", Long.toString(days));
            } else {
                vars.put("daysLeft", "0");
            }
        } else {
            vars.put("plan", "");
            vars.put("endDate", "");
            vars.put("daysLeft", "0");
        }
        return vars;
    }

    private void finalizeRunIfComplete(Long runId) {
        CampaignRun run = runRepository.findById(runId).orElse(null);
        if (run == null) {
            return;
        }
        long pending = itemRepository.countByCampaignRunIdAndStatus(runId, ItemStatus.PENDING);
        if (pending > 0) {
            return;
        }
        run.setStatus(RunStatus.DONE);
        run.setFinishedAt(java.time.Instant.now());
        runRepository.save(run);
    }

    private List<User> selectAudience(CampaignType type, Integer maxPriorSends) {
        List<User> workspace = userRepository.findAll().stream()
                .filter(User::isWorkspaceUser)
                .filter(u -> u.getStatus() == User.UserStatus.ACTIVE)
                .toList();
        if (workspace.isEmpty()) {
            return List.of();
        }
        List<Long> ids = workspace.stream().map(User::getId).toList();
        Map<Long, Subscription> latest = new HashMap<>();
        for (Subscription s : subscriptionRepository.findLatestForUsers(ids)) {
            latest.put(s.getUser().getId(), s);
        }
        LocalDate today = LocalDate.now();
        List<User> matched = new ArrayList<>();
        for (User user : workspace) {
            Subscription sub = latest.get(user.getId());
            if (matches(type, sub, today)) {
                matched.add(user);
            }
        }
        if (maxPriorSends == null) {
            return matched;
        }
        if (maxPriorSends < 0) {
            throw ApiException.badRequest("maxPriorSends must be 0 or greater");
        }
        if (matched.isEmpty()) {
            return matched;
        }
        List<Long> matchedIds = matched.stream().map(User::getId).toList();
        Map<Long, Long> priorSends = new HashMap<>();
        for (Object[] row : itemRepository.countSentByUserIdsAndCampaignType(matchedIds, type)) {
            if (row[0] != null) {
                priorSends.put((Long) row[0], (Long) row[1]);
            }
        }
        int max = maxPriorSends;
        return matched.stream()
                .filter(u -> priorSends.getOrDefault(u.getId(), 0L) <= max)
                .toList();
    }

    private boolean matches(CampaignType type, Subscription sub, LocalDate today) {
        return switch (type) {
            case NO_PURCHASE -> neverPurchased(sub, today);
            case TRIAL_EXPIRED -> trialExpired(sub, today);
            case EXPIRING_SOON -> expiringSoon(sub, today);
            case PAID_ACTIVE -> paidActive(sub, today);
            case TRIAL_ACTIVE -> trialActive(sub, today);
        };
    }

    private boolean paidActive(Subscription sub, LocalDate today) {
        if (sub == null || sub.getPlan() == null) {
            return false;
        }
        return sub.getStatus() == SubscriptionStatus.ACTIVE
                && (sub.getEndDate() == null || !today.isAfter(sub.getEndDate()))
                && isPaidPlan(sub);
    }

    private boolean trialActive(Subscription sub, LocalDate today) {
        if (sub == null) {
            return false;
        }
        return sub.getStatus() == SubscriptionStatus.TRIAL
                && (sub.getEndDate() == null || !today.isAfter(sub.getEndDate()));
    }

    /** No active paid window — trial/free/expired/never paid. */
    private boolean neverPurchased(Subscription sub, LocalDate today) {
        if (sub == null || sub.getPlan() == null) {
            return true;
        }
        boolean paidActive = sub.getStatus() == SubscriptionStatus.ACTIVE
                && (sub.getEndDate() == null || !today.isAfter(sub.getEndDate()))
                && isPaidPlan(sub);
        return !paidActive;
    }

    private boolean trialExpired(Subscription sub, LocalDate today) {
        if (sub == null) {
            return false;
        }
        if (sub.getStatus() != SubscriptionStatus.TRIAL) {
            // also catch trials that flipped to EXPIRED
            return sub.getStatus() == SubscriptionStatus.EXPIRED
                    && sub.getTrialStartedAt() != null
                    && !isPaidPlan(sub);
        }
        return sub.getEndDate() != null && today.isAfter(sub.getEndDate());
    }

    private boolean expiringSoon(Subscription sub, LocalDate today) {
        if (sub == null || sub.getPlan() == null || sub.getEndDate() == null) {
            return false;
        }
        if (sub.getStatus() != SubscriptionStatus.ACTIVE || !isPaidPlan(sub)) {
            return false;
        }
        long days = ChronoUnit.DAYS.between(today, sub.getEndDate());
        return EXPIRING_DAYS.contains(days);
    }

    private static boolean isPaidPlan(Subscription sub) {
        if (sub.getPlan() == null) {
            return false;
        }
        String name = sub.getPlan().getName();
        if ("FREE".equalsIgnoreCase(name)) {
            return false;
        }
        return sub.getPlan().getPrice() != null && sub.getPlan().getPrice().signum() > 0;
    }

    private CampaignType parseType(String raw) {
        try {
            return CampaignType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw ApiException.badRequest(
                    "campaignType must be NO_PURCHASE, TRIAL_EXPIRED, EXPIRING_SOON, PAID_ACTIVE, or TRIAL_ACTIVE");
        }
    }

    private DeliveryChannel parseChannel(String raw) {
        try {
            return DeliveryChannel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw ApiException.badRequest("channel must be EMAIL, WHATSAPP, or BOTH");
        }
    }

    private CampaignRunResponse toResponse(CampaignRun run) {
        TipVideo tip = run.getTipVideo();
        int pending = (int) itemRepository.countByCampaignRunIdAndStatus(run.getId(), ItemStatus.PENDING);
        return new CampaignRunResponse(
                run.getUuid(),
                run.getCampaignType().name(),
                run.getChannel().name(),
                run.getPromoCode(),
                run.getMaxPriorSends(),
                run.getStatus().name(),
                run.getTotalRecipients(),
                run.getSentCount(),
                run.getSkippedCount(),
                run.getFailedCount(),
                pending,
                run.getPauseReason(),
                run.getNotes(),
                tip == null ? null : tip.getUuid(),
                tip == null ? null : tip.getTitle(),
                run.getCreatedAt(),
                run.getStartedAt(),
                run.getFinishedAt(),
                whatsAppOutboundService.capabilityMessage()
        );
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
