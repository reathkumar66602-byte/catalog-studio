package com.catalogstudio.subscription.repository;

import com.catalogstudio.subscription.entity.Subscription;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    @EntityGraph(attributePaths = {"plan"})
    Optional<Subscription> findFirstByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"plan", "pendingPlan", "user"})
    @Query("""
            SELECT s FROM Subscription s
            WHERE s.user.id IN :userIds
              AND s.createdAt = (
                  SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = s.user.id
              )
            """)
    List<Subscription> findLatestForUsers(@Param("userIds") Collection<Long> userIds);

    @Query(
            value = """
                    SELECT u.uuid, u.id, u.name, u.email, u.mobile, p.name, p.billingCycle, s.endDate
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    ORDER BY s.endDate ASC, u.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    """
    )
    Page<Object[]> findExpiringPaid(
            @Param("today") LocalDate today,
            @Param("monthlyUntil") LocalDate monthlyUntil,
            @Param("longUntil") LocalDate longUntil,
            @Param("q") String q,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT u.uuid, u.id, u.name, u.email, u.mobile, p.name, p.billingCycle, s.endDate
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND u.id IN :storeOwnerIds
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    ORDER BY s.endDate ASC, u.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND u.id IN :storeOwnerIds
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    """
    )
    Page<Object[]> findExpiringPaidForStoreOwners(
            @Param("today") LocalDate today,
            @Param("monthlyUntil") LocalDate monthlyUntil,
            @Param("longUntil") LocalDate longUntil,
            @Param("q") String q,
            @Param("storeOwnerIds") Collection<Long> storeOwnerIds,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT u.uuid, u.id, u.name, u.email, u.mobile, p.name, p.billingCycle, s.endDate
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND u.id NOT IN :storeOwnerIds
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    ORDER BY s.endDate ASC, u.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM Subscription s
                    JOIN s.user u
                    JOIN s.plan p
                    WHERE u.status = com.catalogstudio.user.entity.User.UserStatus.ACTIVE
                      AND u.role IN (
                          com.catalogstudio.user.entity.User.Role.USER,
                          com.catalogstudio.user.entity.User.Role.SELLER
                      )
                      AND s.status = com.catalogstudio.subscription.entity.Subscription.SubscriptionStatus.ACTIVE
                      AND p.price > 0
                      AND s.endDate >= :today
                      AND u.id NOT IN :storeOwnerIds
                      AND s.createdAt = (
                          SELECT MAX(s2.createdAt) FROM Subscription s2 WHERE s2.user.id = u.id
                      )
                      AND (
                          (UPPER(p.billingCycle) IN ('MONTHLY', 'MONTH') AND s.endDate <= :monthlyUntil)
                          OR (UPPER(p.billingCycle) NOT IN ('MONTHLY', 'MONTH') AND s.endDate <= :longUntil)
                      )
                      AND (
                          :q = ''
                          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR COALESCE(u.mobile, '') LIKE CONCAT('%', :q, '%')
                      )
                    """
    )
    Page<Object[]> findExpiringPaidExcludingStoreOwners(
            @Param("today") LocalDate today,
            @Param("monthlyUntil") LocalDate monthlyUntil,
            @Param("longUntil") LocalDate longUntil,
            @Param("q") String q,
            @Param("storeOwnerIds") Collection<Long> storeOwnerIds,
            Pageable pageable
    );
}
