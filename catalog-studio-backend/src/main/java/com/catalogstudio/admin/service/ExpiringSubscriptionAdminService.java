package com.catalogstudio.admin.service;

import com.catalogstudio.admin.client.SupplierStoreOwnerClient;
import com.catalogstudio.admin.dto.ExpiringSubscriptionRow;
import com.catalogstudio.admin.dto.ExpiryNotifyResult;
import com.catalogstudio.audit.service.AuditService;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.subscription.entity.Subscription;
import com.catalogstudio.subscription.entity.SubscriptionExpiryNotice;
import com.catalogstudio.subscription.repository.SubscriptionExpiryNoticeRepository;
import com.catalogstudio.subscription.repository.SubscriptionExpiringQueryRepository;
import com.catalogstudio.subscription.repository.SubscriptionRepository;
import com.catalogstudio.subscription.service.SubscriptionExpiryWindows;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExpiringSubscriptionAdminService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int NOTICE_COOLDOWN_HOURS = 12;
    private static final int BULK_NOTIFY_CAP = 50;

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionExpiringQueryRepository expiringQueryRepository;
    private final SubscriptionExpiryNoticeRepository noticeRepository;
    private final UserRepository userRepository;
    private final SupplierStoreOwnerClient storeOwnerClient;
    private final TemplatedEmailService templatedEmailService;
    private final AuditService auditService;
    private final CatalogStudioProperties properties;

    @Transactional(readOnly = true)
    public Page<ExpiringSubscriptionRow> list(String q, String category, int page, int size, String sort) {
        String normalized = SubscriptionExpiryWindows.normalizeCategory(category);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDate today = LocalDate.now();
        String query = StringUtils.hasText(q) ? q.trim() : "";
        SortSpec sortSpec = parseSort(sort);
        boolean categorySort = "category".equals(sortSpec.field());
        Set<Long> storeOwners = loadStoreOwners(!"ALL".equals(normalized) || categorySort);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        CollectionFilter filter = collectionFilter(normalized, storeOwners);
        if (filter.emptyResult()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        Page<Object[]> rows = expiringQueryRepository.findExpiring(
                today,
                SubscriptionExpiryWindows.monthlyUntil(today),
                SubscriptionExpiryWindows.longTermUntil(today),
                query,
                filter.includeUserIds(),
                filter.excludeUserIds(),
                storeOwners,
                sortSpec.field(),
                sortSpec.ascending(),
                pageable);
        Map<Long, Instant> notices = latestNotices(rows.getContent());
        return rows.map(row -> toRow(row, storeOwners, today, notices));
    }

    @Transactional
    public ExpiryNotifyResult notifyOne(UUID userUuid) {
        User actor = currentAdmin();
        User target = userRepository.findByUuid(userUuid)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        NoticeOutcome outcome = sendNotice(actor, target, LocalDate.now(), loadStoreOwners(true));
        return switch (outcome) {
            case SENT -> new ExpiryNotifyResult(1, 0, 0, "Expiry reminder sent");
            case SKIPPED -> new ExpiryNotifyResult(0, 1, 0, "Reminder already sent in the last 12 hours, or this plan is outside the notice window");
            case FAILED -> new ExpiryNotifyResult(0, 0, 1, "Could not send the expiry reminder");
        };
    }

    @Transactional
    public ExpiryNotifyResult notifyPage(String q, String category, int page, int size, String sort) {
        User actor = currentAdmin();
        Page<ExpiringSubscriptionRow> rows = list(q, category, page, Math.min(size, BULK_NOTIFY_CAP), sort);
        int sent = 0;
        int skipped = 0;
        int failed = 0;
        Set<Long> storeOwners = loadStoreOwners(true);
        LocalDate today = LocalDate.now();
        for (ExpiringSubscriptionRow row : rows.getContent()) {
            User target = userRepository.findByUuid(row.id()).orElse(null);
            if (target == null) {
                failed++;
                continue;
            }
            NoticeOutcome outcome = sendNotice(actor, target, today, storeOwners);
            switch (outcome) {
                case SENT -> sent++;
                case SKIPPED -> skipped++;
                case FAILED -> failed++;
            }
        }
        return new ExpiryNotifyResult(
                sent,
                skipped,
                failed,
                "Sent " + sent + ", skipped " + skipped + ", failed " + failed);
    }

    private NoticeOutcome sendNotice(User actor, User target, LocalDate today, Set<Long> storeOwners) {
        if (target.getStatus() != User.UserStatus.ACTIVE || !target.isWorkspaceUser() || target.isStaff()) {
            return NoticeOutcome.SKIPPED;
        }
        if (!StringUtils.hasText(target.getEmail())) {
            return NoticeOutcome.FAILED;
        }
        Subscription sub = subscriptionRepository.findFirstByUserIdOrderByCreatedAtDesc(target.getId()).orElse(null);
        if (sub == null || sub.getPlan() == null || sub.getEndDate() == null) {
            return NoticeOutcome.SKIPPED;
        }
        if (sub.getStatus() != Subscription.SubscriptionStatus.ACTIVE
                || !SubscriptionExpiryWindows.inNoticeWindow(sub.getPlan().getBillingCycle(), sub.getEndDate(), today)) {
            return NoticeOutcome.SKIPPED;
        }
        Instant cooldownAfter = Instant.now().minus(NOTICE_COOLDOWN_HOURS, ChronoUnit.HOURS);
        if (noticeRepository.existsByUserIdAndSentAtAfter(target.getId(), cooldownAfter)) {
            return NoticeOutcome.SKIPPED;
        }
        long daysLeft = SubscriptionExpiryWindows.daysLeft(sub.getEndDate(), today);
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", StringUtils.hasText(target.getName()) ? target.getName().trim() : "there");
        vars.put("email", target.getEmail().trim());
        vars.put("plan", sub.getPlan().getName());
        vars.put("endDate", sub.getEndDate().toString());
        vars.put("daysLeft", Long.toString(daysLeft));
        String origin = properties.cors() == null ? "https://www.catalogstudio.in" : properties.cors().publicAppOrigin();
        vars.put("loginLink", origin + "/subscription");
        boolean mailed = templatedEmailService.send("subscription-expiring-soon", target.getEmail().trim(), vars);
        if (!mailed) {
            log.warn("Expiry reminder email failed for {}", target.getEmail());
            return NoticeOutcome.FAILED;
        }
        noticeRepository.save(SubscriptionExpiryNotice.builder()
                .userId(target.getId())
                .sentByUserId(actor.getId())
                .planName(sub.getPlan().getName())
                .endDate(sub.getEndDate())
                .daysLeft((int) daysLeft)
                .sentAt(Instant.now())
                .build());
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("plan", sub.getPlan().getName());
        audit.put("endDate", sub.getEndDate().toString());
        audit.put("daysLeft", daysLeft);
        audit.put("storeOwner", storeOwners.contains(target.getId()));
        auditService.log(actor, "SUBSCRIPTION_EXPIRY_NOTICE", "USER", target.getUuid().toString(), null, audit);
        return NoticeOutcome.SENT;
    }

    private Map<Long, Instant> latestNotices(List<Object[]> rows) {
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = new ArrayList<>();
        for (Object[] row : rows) {
            ids.add(((Number) row[1]).longValue());
        }
        Map<Long, Instant> latest = new HashMap<>();
        for (SubscriptionExpiryNotice notice : noticeRepository.findLatestForUsers(ids)) {
            latest.put(notice.getUserId(), notice.getSentAt());
        }
        return latest;
    }

    private ExpiringSubscriptionRow toRow(
            Object[] row,
            Set<Long> storeOwners,
            LocalDate today,
            Map<Long, Instant> notices
    ) {
        UUID uuid = row[0] instanceof UUID value ? value : UUID.fromString(String.valueOf(row[0]));
        Long userId = ((Number) row[1]).longValue();
        LocalDate endDate = row[7] instanceof LocalDate date ? date : LocalDate.parse(String.valueOf(row[7]));
        boolean storeOwner = storeOwners.contains(userId);
        return new ExpiringSubscriptionRow(
                uuid,
                row[2] == null ? "" : String.valueOf(row[2]),
                row[3] == null ? "" : String.valueOf(row[3]),
                row[4] == null ? null : String.valueOf(row[4]),
                row[5] == null ? "" : String.valueOf(row[5]),
                row[6] == null ? "" : String.valueOf(row[6]),
                endDate.toString(),
                SubscriptionExpiryWindows.daysLeft(endDate, today),
                storeOwner,
                storeOwner ? "STORE" : "SELLER",
                notices.get(userId)
        );
    }

    private CollectionFilter collectionFilter(String category, Set<Long> storeOwners) {
        if ("STORE".equals(category)) {
            return storeOwners.isEmpty()
                    ? CollectionFilter.none()
                    : new CollectionFilter(storeOwners, null, false);
        }
        if ("SELLER".equals(category) && !storeOwners.isEmpty()) {
            return new CollectionFilter(null, storeOwners, false);
        }
        return new CollectionFilter(null, null, false);
    }

    private static SortSpec parseSort(String sort) {
        String raw = StringUtils.hasText(sort) ? sort.trim() : "endDate,asc";
        String[] parts = raw.split(",", 2);
        String field = SubscriptionExpiringQueryRepository.normalizeField(parts[0]);
        boolean ascending = parts.length < 2 || SubscriptionExpiringQueryRepository.ascending(parts[1]);
        return new SortSpec(field, ascending);
    }

    private Set<Long> loadStoreOwners(boolean required) {
        try {
            return storeOwnerClient.ownerUserIds();
        } catch (RuntimeException ex) {
            if (required) {
                throw ApiException.unavailable("Could not load supplier store owners. Try again in a moment.");
            }
            log.warn("Supplier store owner lookup skipped for expiring-plan list: {}", ex.toString());
            return Set.of();
        }
    }

    private User currentAdmin() {
        return userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
    }

    private enum NoticeOutcome {
        SENT, SKIPPED, FAILED
    }

    private record SortSpec(String field, boolean ascending) {}

    private record CollectionFilter(Set<Long> includeUserIds, Set<Long> excludeUserIds, boolean emptyResult) {
        static CollectionFilter none() {
            return new CollectionFilter(null, null, true);
        }
    }
}
