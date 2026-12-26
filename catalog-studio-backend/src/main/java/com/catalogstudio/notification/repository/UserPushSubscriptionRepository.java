package com.catalogstudio.notification.repository;

import com.catalogstudio.notification.entity.UserPushSubscription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserPushSubscriptionRepository extends JpaRepository<UserPushSubscription, Long> {

    Optional<UserPushSubscription> findByEndpointHash(String endpointHash);

    List<UserPushSubscription> findByUserIdAndActiveTrue(Long userId);

    long countByUserIdAndActiveTrue(Long userId);

    @Query(
            value = "SELECT DISTINCT s.userId FROM UserPushSubscription s WHERE s.active = true ORDER BY s.userId ASC",
            countQuery = "SELECT COUNT(DISTINCT s.userId) FROM UserPushSubscription s WHERE s.active = true")
    Page<Long> findDistinctActiveUserIds(Pageable pageable);
}
