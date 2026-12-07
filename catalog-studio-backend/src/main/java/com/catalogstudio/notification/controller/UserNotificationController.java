package com.catalogstudio.notification.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.notification.entity.UserNotification;
import com.catalogstudio.notification.service.UserNotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications")
public class UserNotificationController {

    private final UserNotificationService notificationService;

    @GetMapping
    public ApiResponse<List<UserNotificationResponse>> mine(
            @RequestParam(defaultValue = "50") int limit
    ) {
        return ApiResponse.ok(notificationService.listMine(limit).stream()
                .map(UserNotificationResponse::from)
                .toList());
    }

    @PostMapping("/{id}/read")
    public ApiResponse<UserNotificationResponse> markRead(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Notification marked as read",
                UserNotificationResponse.from(notificationService.markRead(id)));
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
