package com.catalogstudio.notification.repository;

import com.catalogstudio.notification.entity.UserNotification;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    List<UserNotification> findByUser_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<UserNotification> findByUuidAndUser_Id(UUID uuid, Long userId);
}
