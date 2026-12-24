package com.catalogstudio.subscription.repository;

import com.catalogstudio.subscription.entity.SubscriptionExpiryNotice;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionExpiryNoticeRepository extends JpaRepository<SubscriptionExpiryNotice, Long> {

    Optional<SubscriptionExpiryNotice> findFirstByUserIdOrderBySentAtDesc(Long userId);

    boolean existsByUserIdAndSentAtAfter(Long userId, Instant sentAt);

    @Query("""
            SELECT n FROM SubscriptionExpiryNotice n
            WHERE n.userId IN :userIds
              AND n.sentAt = (
                  SELECT MAX(n2.sentAt) FROM SubscriptionExpiryNotice n2 WHERE n2.userId = n.userId
              )
            """)
    List<SubscriptionExpiryNotice> findLatestForUsers(@Param("userIds") Collection<Long> userIds);
}
