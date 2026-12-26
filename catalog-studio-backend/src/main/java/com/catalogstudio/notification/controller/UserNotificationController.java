package com.catalogstudio.notification.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.notification.entity.UserNotification;
import com.catalogstudio.notification.entity.UserNotificationPreference;
import com.catalogstudio.notification.entity.UserPushSubscription;
import com.catalogstudio.notification.service.PushSubscriptionService;
import com.catalogstudio.notification.service.PushSubscriptionService.PreferenceCommand;
import com.catalogstudio.notification.service.PushSubscriptionService.PublicKeyStatus;
import com.catalogstudio.notification.service.PushSubscriptionService.SubscribeCommand;
import com.catalogstudio.notification.service.UserNotificationService;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications")
public class UserNotificationController {

    private final UserNotificationService notificationService;
    private final PushSubscriptionService pushSubscriptionService;

    @GetMapping
    public ApiResponse<List<UserNotificationResponse>> mine(
            @RequestParam(defaultValue = "50") int limit
    ) {
        return ApiResponse.ok(notificationService.listMine(limit).stream()
                .map(UserNotificationResponse::from)
                .toList());
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.unreadCountMine()));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<UserNotificationResponse> markRead(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Notification marked as read",
                UserNotificationResponse.from(notificationService.markRead(id)));
    }

    @PostMapping("/read-all")
    public ApiResponse<Map<String, Integer>> markAllRead() {
        return ApiResponse.ok(
                "All notifications marked as read",
                Map.of("updated", notificationService.markAllReadMine()));
    }

    // --- Web Push subscription & preferences ----------------------------------------------

    @GetMapping("/push/public-key")
    public ApiResponse<PublicKeyStatus> pushPublicKey() {
        return ApiResponse.ok(pushSubscriptionService.publicKeyStatus(SecurityUtils.currentUserId()));
    }

    @PostMapping("/push/subscribe")
    public ApiResponse<Map<String, Object>> subscribePush(
            @Valid @RequestBody PushSubscribeRequest request,
            HttpServletRequest httpRequest
    ) {
        UserPushSubscription saved = pushSubscriptionService.subscribe(
                SecurityUtils.currentUserId(),
                new SubscribeCommand(request.endpoint(), request.p256dh(), request.auth(), request.deviceLabel()),
                httpRequest.getHeader("User-Agent"));
        return ApiResponse.ok(
                "Push notifications enabled on this device",
                Map.of("id", saved.getUuid(), "active", saved.isActive()));
    }

    @DeleteMapping("/push/subscribe")
    public ApiResponse<Void> unsubscribePush(@RequestBody(required = false) Map<String, String> body) {
        String endpoint = body == null ? null : body.get("endpoint");
        pushSubscriptionService.unsubscribe(SecurityUtils.currentUserId(), endpoint);
        return ApiResponse.okMessage("Push notifications disabled on this device");
    }

    @PostMapping("/push/test")
    public ApiResponse<Map<String, Integer>> sendTestPush() {
        int delivered = notificationService.sendTestPushMine();
        return ApiResponse.ok(
                delivered > 0 ? "Test notification sent" : "No active push devices found for this account",
                Map.of("delivered", delivered));
    }

    @GetMapping("/preferences")
    public ApiResponse<NotificationPreferencesResponse> preferences() {
        return ApiResponse.ok(NotificationPreferencesResponse.from(
                pushSubscriptionService.getPreferences(SecurityUtils.currentUserId())));
    }

    @PutMapping("/preferences")
    public ApiResponse<NotificationPreferencesResponse> updatePreferences(
            @RequestBody NotificationPreferencesRequest request
    ) {
        UserNotificationPreference saved = pushSubscriptionService.updatePreferences(
                SecurityUtils.currentUserId(),
                new PreferenceCommand(
                        request.pushEnabled(),
                        request.orderReceivedEnabled(),
                        request.orderUpdatesEnabled(),
                        request.inventoryUpdatesEnabled(),
                        request.promotionsEnabled()));
        return ApiResponse.ok("Notification preferences updated", NotificationPreferencesResponse.from(saved));
    }

    public record PushSubscribeRequest(
            @NotBlank String endpoint,
            @NotBlank String p256dh,
            @NotBlank String auth,
            String deviceLabel
    ) {}

    public record NotificationPreferencesRequest(
            Boolean pushEnabled,
            Boolean orderReceivedEnabled,
            Boolean orderUpdatesEnabled,
            Boolean inventoryUpdatesEnabled,
            Boolean promotionsEnabled
    ) {}

    public record NotificationPreferencesResponse(
            boolean pushEnabled,
            boolean orderReceivedEnabled,
            boolean orderUpdatesEnabled,
            boolean inventoryUpdatesEnabled,
            boolean promotionsEnabled
    ) {
        static NotificationPreferencesResponse from(UserNotificationPreference pref) {
            return new NotificationPreferencesResponse(
                    pref.isPushEnabled(),
                    pref.isOrderReceivedEnabled(),
                    pref.isOrderUpdatesEnabled(),
                    pref.isInventoryUpdatesEnabled(),
                    pref.isPromotionsEnabled());
        }
    }

    public record UserNotificationResponse(
            UUID uuid,
            String category,
            String title,
            String body,
            String deepLink,
            String payloadJson,
            Instant readAt,
            Instant createdAt
    ) {
        static UserNotificationResponse from(UserNotification notification) {
            return new UserNotificationResponse(
                    notification.getUuid(),
                    notification.getCategory(),
                    notification.getTitle(),
                    notification.getBody(),
                    notification.getDeepLink(),
                    notification.getPayloadJson(),
                    notification.getReadAt(),
                    notification.getCreatedAt());
        }
    }
}
