package com.catalogstudio.notification.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.notification.entity.UserNotification;
import com.catalogstudio.notification.repository.UserNotificationRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserNotificationService {

    private final UserNotificationRepository notificationRepository;
    private final UserRepository userRepository;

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
        return notificationRepository.save(UserNotification.builder()
                .user(user)
                .category(category)
                .title(title)
                .body(body)
                .deepLink(deepLink)
                .build());
    }

    @Transactional(readOnly = true)
    public List<UserNotification> listMine(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return notificationRepository.findByUser_IdOrderByCreatedAtDesc(
                SecurityUtils.currentUserId(), PageRequest.of(0, safeLimit));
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
}
