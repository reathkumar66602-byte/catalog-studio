package com.catalogstudio.notification.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.notification.entity.UserNotificationPreference;
import com.catalogstudio.notification.entity.UserPushSubscription;
import com.catalogstudio.notification.repository.UserNotificationPreferenceRepository;
import com.catalogstudio.notification.repository.UserPushSubscriptionRepository;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    public static final String CAT_ORDER_RECEIVED = "ORDER_RECEIVED";
    public static final String CAT_ORDER_UPDATE = "ORDER_UPDATE";
    public static final String CAT_INVENTORY = "INVENTORY";
    public static final String CAT_LIVE_STOCK = "LIVE_STOCK";
    public static final String CAT_CAMPAIGN = "CAMPAIGN";

    private final WebPushProperties properties;
    private final WebPushSenderService senderService;
    private final UserPushSubscriptionRepository subscriptionRepository;
    private final UserNotificationPreferenceRepository preferenceRepository;

    public PublicKeyStatus publicKeyStatus(Long userId) {
        long activeDevices = userId == null ? 0 : subscriptionRepository.countByUserIdAndActiveTrue(userId);
        return new PublicKeyStatus(
                senderService.isReady(),
                senderService.isReady() ? properties.getVapidPublicKey().trim() : "",
                activeDevices);
    }

    @Transactional
    public UserPushSubscription subscribe(Long userId, SubscribeCommand cmd, String userAgent) {
        String endpoint = validateEndpoint(cmd.endpoint());
        if (!StringUtils.hasText(cmd.p256dh()) || !StringUtils.hasText(cmd.auth())) {
            throw ApiException.badRequest("Push encryption keys (p256dh and auth) are required");
        }
        String hash = sha256(endpoint);
        UserPushSubscription sub = subscriptionRepository.findByEndpointHash(hash)
                .orElseGet(() -> UserPushSubscription.builder().endpointHash(hash).build());

        // Rebind device to the currently authenticated user (safe on shared devices).
        sub.setUserId(userId);
        sub.setEndpoint(endpoint);
        sub.setP256dh(cmd.p256dh().trim());
        sub.setAuth(cmd.auth().trim());
        sub.setUserAgent(trimMax(userAgent, 300));
        sub.setDeviceLabel(trimMax(cmd.deviceLabel(), 120));
        sub.setActive(true);
        sub.setFailCount(0);
        return subscriptionRepository.save(sub);
    }

    @Transactional
    public void unsubscribe(Long userId, String endpoint) {
        if (!StringUtils.hasText(endpoint)) {
            return;
        }
        String hash = sha256(endpoint.trim());
        subscriptionRepository.findByEndpointHash(hash).ifPresent(sub -> {
            if (userId == null || userId.equals(sub.getUserId())) {
                sub.setActive(false);
                subscriptionRepository.save(sub);
            }
        });
    }

    @Transactional(readOnly = true)
    public UserNotificationPreference getPreferences(Long userId) {
        return preferenceRepository.findById(userId)
                .orElseGet(() -> UserNotificationPreference.defaults(userId));
    }

    @Transactional
    public UserNotificationPreference updatePreferences(Long userId, PreferenceCommand cmd) {
        UserNotificationPreference pref = preferenceRepository.findById(userId)
                .orElseGet(() -> UserNotificationPreference.defaults(userId));
        if (cmd.pushEnabled() != null) pref.setPushEnabled(cmd.pushEnabled());
        if (cmd.orderReceivedEnabled() != null) pref.setOrderReceivedEnabled(cmd.orderReceivedEnabled());
        if (cmd.orderUpdatesEnabled() != null) pref.setOrderUpdatesEnabled(cmd.orderUpdatesEnabled());
        if (cmd.inventoryUpdatesEnabled() != null) pref.setInventoryUpdatesEnabled(cmd.inventoryUpdatesEnabled());
        if (cmd.promotionsEnabled() != null) pref.setPromotionsEnabled(cmd.promotionsEnabled());
        return preferenceRepository.save(pref);
    }

    @Transactional(readOnly = true)
    public boolean isCategoryAllowed(Long userId, String category) {
        UserNotificationPreference pref = getPreferences(userId);
        if (category == null) return true;
        return switch (category.toUpperCase(Locale.ROOT)) {
            case CAT_ORDER_RECEIVED -> pref.isOrderReceivedEnabled();
            case CAT_ORDER_UPDATE -> pref.isOrderUpdatesEnabled();
            case CAT_INVENTORY, CAT_LIVE_STOCK -> pref.isInventoryUpdatesEnabled();
            case CAT_CAMPAIGN -> pref.isPromotionsEnabled();
            default -> true;
        };
    }

    @Transactional(readOnly = true)
    public boolean isPushAllowed(Long userId, String category) {
        UserNotificationPreference pref = getPreferences(userId);
        if (!pref.isPushEnabled()) {
            return false;
        }
        return isCategoryAllowed(userId, category);
    }

    private static String validateEndpoint(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw ApiException.badRequest("Push endpoint URL is required");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 2048) {
            throw ApiException.badRequest("Push endpoint URL is too long");
        }
        try {
            URI uri = URI.create(trimmed);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !StringUtils.hasText(uri.getHost())) {
                throw ApiException.badRequest("Push endpoint must be a valid HTTPS URL");
            }
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Push endpoint must be a valid HTTPS URL");
        }
        return trimmed;
    }

    private static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String trimMax(String raw, int max) {
        if (!StringUtils.hasText(raw)) return null;
        String t = raw.trim();
        return t.length() <= max ? t : t.substring(0, max);
    }

    public record PublicKeyStatus(boolean configured, String publicKey, long activeDevices) {}

    public record SubscribeCommand(String endpoint, String p256dh, String auth, String deviceLabel) {}

    public record PreferenceCommand(
            Boolean pushEnabled,
            Boolean orderReceivedEnabled,
            Boolean orderUpdatesEnabled,
            Boolean inventoryUpdatesEnabled,
            Boolean promotionsEnabled
    ) {}
}
