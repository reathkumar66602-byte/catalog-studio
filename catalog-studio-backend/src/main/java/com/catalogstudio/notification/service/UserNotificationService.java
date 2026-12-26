package com.catalogstudio.notification.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.notification.entity.UserNotification;
import com.catalogstudio.notification.repository.UserNotificationRepository;
import com.catalogstudio.notification.repository.UserPushSubscriptionRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserNotificationService {

    private static final int BROADCAST_PAGE_SIZE = 200;

    private final UserNotificationRepository notificationRepository;
    private final UserPushSubscriptionRepository pushSubscriptionRepository;
    private final UserRepository userRepository;
    private final PushSubscriptionService pushSubscriptionService;
    private final WebPushSenderService webPushSenderService;
    private final WebPushProperties webPushProperties;

    @Transactional
    public UserNotification notify(
            Long userId,
            String category,
            String title,
            String body,
            String deepLink
    ) {
        if (title == null || title.isBlank()) {
            throw ApiException.badRequest("Notification title is required");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        UserNotification saved = notificationRepository.save(UserNotification.builder()
                .user(user)
                .category(category)
                .title(trimMax(title, 200))
                .body(body)
                .deepLink(trimMax(deepLink, 500))
                .build());
        if (pushSubscriptionService.isPushAllowed(userId, category)) {
            webPushSenderService.sendToUserAsync(
                    userId, saved.getUuid(), saved.getCategory(), saved.getTitle(), saved.getBody(), saved.getDeepLink());
        }
        return saved;
    }

    /**
     * Idempotent, preference-aware notification used by async event listeners.
     * Never throws if the user is missing or if {@code dedupKey} was already delivered.
     */
    @Transactional
    public Optional<UserNotification> notifySafe(
            Long userId,
            String category,
            String title,
            String body,
            String deepLink,
            String dedupKey
    ) {
        if (userId == null || !StringUtils.hasText(title)) {
            return Optional.empty();
        }
        if (!pushSubscriptionService.isCategoryAllowed(userId, category)) {
            return Optional.empty();
        }
        String cleanDedup = trimMax(dedupKey, 160);
        if (StringUtils.hasText(cleanDedup) && notificationRepository.existsByDedupKey(cleanDedup)) {
            return Optional.empty();
        }
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return Optional.empty();
        }
        try {
            UserNotification saved = notificationRepository.save(UserNotification.builder()
                    .user(userOpt.get())
                    .category(category)
                    .title(trimMax(title, 200))
                    .body(body)
                    .deepLink(trimMax(deepLink, 500))
                    .dedupKey(cleanDedup)
                    .build());
            if (pushSubscriptionService.isPushAllowed(userId, category)) {
                webPushSenderService.sendToUserAsync(
                        userId, saved.getUuid(), saved.getCategory(), saved.getTitle(), saved.getBody(), saved.getDeepLink());
            }
            return Optional.of(saved);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent delivery of the same dedupKey — idempotently ignore.
            return Optional.empty();
        } catch (Exception ex) {
            log.warn("Could not deliver notification to user {}: {}", userId, ex.toString());
            return Optional.empty();
        }
    }

    /**
     * Scalable paginated broadcast when a store publishes a new product to Live Stock.
     * Targets opted-in users with active push subscriptions (excluding the store's own staff already notified).
     */
    public int broadcastLiveStockNewProduct(
            Set<Long> excludeUserIds,
            String title,
            String body,
            String deepLink,
            String dedupKeyPrefix
    ) {
        int maxRecipients = Math.max(100, webPushProperties.getBroadcastMaxRecipients());
        int sent = 0;
        int pageNum = 0;
        while (sent < maxRecipients) {
            Page<Long> page = pushSubscriptionRepository.findDistinctActiveUserIds(
                    PageRequest.of(pageNum, BROADCAST_PAGE_SIZE));
            if (page.isEmpty()) {
                break;
            }
            for (Long uid : page.getContent()) {
                if (sent >= maxRecipients) {
                    break;
                }
                if (excludeUserIds != null && excludeUserIds.contains(uid)) {
                    continue;
                }
                String dedup = StringUtils.hasText(dedupKeyPrefix) ? dedupKeyPrefix + ":" + uid : null;
                if (notifySafe(uid, PushSubscriptionService.CAT_LIVE_STOCK, title, body, deepLink, dedup).isPresent()) {
                    sent++;
                }
            }
            if (!page.hasNext()) {
                break;
            }
            pageNum++;
        }
        return sent;
    }

    @Transactional(readOnly = true)
    public List<UserNotification> listMine(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return notificationRepository.findByUser_IdOrderByCreatedAtDesc(
                SecurityUtils.currentUserId(), PageRequest.of(0, safeLimit));
    }

    @Transactional(readOnly = true)
    public long unreadCountMine() {
        return notificationRepository.countByUser_IdAndReadAtIsNull(SecurityUtils.currentUserId());
    }

    @Transactional
    public UserNotification markRead(UUID uuid) {
        UserNotification notification = notificationRepository
                .findByUuidAndUser_Id(uuid, SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
        }
        return notificationRepository.save(notification);
    }

    @Transactional
    public int markAllReadMine() {
        return notificationRepository.markAllReadByUserId(SecurityUtils.currentUserId(), Instant.now());
    }

    public int sendTestPushMine() {
        Long userId = SecurityUtils.currentUserId();
        return webPushSenderService.sendTestNow(
                userId,
                "Catalog Studio notifications are live",
                "You will now get instant alerts for new store orders, dispatches, and inventory updates.",
                "/dashboard");
    }

    private static String trimMax(String raw, int max) {
        if (raw == null) return null;
        String t = raw.trim();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
