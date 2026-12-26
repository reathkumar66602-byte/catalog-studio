package com.catalogstudio.notification.repository;

import com.catalogstudio.notification.entity.UserNotification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    List<UserNotification> findByUser_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<UserNotification> findByUuidAndUser_Id(UUID uuid, Long userId);

    boolean existsByDedupKey(String dedupKey);

    long countByUser_IdAndReadAtIsNull(Long userId);

    @Modifying
    @Query("UPDATE UserNotification n SET n.readAt = :now WHERE n.user.id = :userId AND n.readAt IS NULL")
    int markAllReadByUserId(@Param("userId") Long userId, @Param("now") Instant now);
}
