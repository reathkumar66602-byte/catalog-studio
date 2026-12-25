package com.catalogstudio.subscription.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SubscriptionExpiringQueryRepository {

    private static final String FROM_WHERE = """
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
            """;

    private final EntityManager entityManager;

    public Page<Object[]> findExpiring(
            LocalDate today,
            LocalDate monthlyUntil,
            LocalDate longUntil,
            String q,
            Collection<Long> includeUserIds,
            Collection<Long> excludeUserIds,
            Collection<Long> storeOwnerIds,
            String sortField,
            boolean ascending,
            Pageable pageable
    ) {
        String filters = filters(includeUserIds, excludeUserIds);
        boolean categoryOrder = "category".equals(sortField) && storeOwnerIds != null && !storeOwnerIds.isEmpty();
        String orderBy = orderBy(sortField, ascending, storeOwnerIds);
        TypedQuery<Object[]> query = entityManager.createQuery(
                "SELECT u.uuid, u.id, u.name, u.email, u.mobile, p.name, p.billingCycle, s.endDate "
                        + FROM_WHERE
                        + filters
                        + orderBy,
                Object[].class);
        bind(query, today, monthlyUntil, longUntil, q, includeUserIds, excludeUserIds, storeOwnerIds, categoryOrder);
        query.setFirstResult((int) pageable.getOffset());
        query.setMaxResults(pageable.getPageSize());

        TypedQuery<Long> countQuery = entityManager.createQuery(
                "SELECT COUNT(s) " + FROM_WHERE + filters,
                Long.class);
        bind(countQuery, today, monthlyUntil, longUntil, q, includeUserIds, excludeUserIds, storeOwnerIds, false);
        long total = countQuery.getSingleResult();
        List<Object[]> rows = query.getResultList();
        return new PageImpl<>(rows, pageable, total);
    }

    private static String filters(Collection<Long> includeUserIds, Collection<Long> excludeUserIds) {
        StringBuilder filters = new StringBuilder();
        if (includeUserIds != null) {
            filters.append(" AND u.id IN :includeUserIds");
        }
        if (excludeUserIds != null) {
            filters.append(" AND u.id NOT IN :excludeUserIds");
        }
        return filters.toString();
    }

    private static String orderBy(String sortField, boolean ascending, Collection<Long> storeOwnerIds) {
        String direction = ascending ? "ASC" : "DESC";
        String field = sortField == null ? "endDate" : sortField;
        return switch (field) {
            case "name" -> " ORDER BY LOWER(COALESCE(u.name, '')) " + direction
                    + ", LOWER(COALESCE(u.email, '')) " + direction
                    + ", u.id ASC";
            case "category" -> storeOwnerIds == null || storeOwnerIds.isEmpty()
                    ? " ORDER BY s.endDate ASC, u.id ASC"
                    : " ORDER BY CASE WHEN u.id IN :storeOwnerIds THEN 1 ELSE 0 END " + direction
                    + ", s.endDate ASC, u.id ASC";
            case "plan" -> " ORDER BY LOWER(COALESCE(p.name, '')) " + direction
                    + ", LOWER(COALESCE(p.billingCycle, '')) " + direction
                    + ", u.id ASC";
            case "lastNotifiedAt" -> " ORDER BY (SELECT MAX(n.sentAt) FROM SubscriptionExpiryNotice n WHERE n.userId = u.id) "
                    + direction
                    + (ascending ? " NULLS FIRST" : " NULLS LAST")
                    + ", u.id ASC";
            case "daysLeft", "endDate" -> " ORDER BY s.endDate " + direction + ", u.id ASC";
            default -> " ORDER BY s.endDate " + direction + ", u.id ASC";
        };
    }

    private static void bind(
            TypedQuery<?> query,
            LocalDate today,
            LocalDate monthlyUntil,
            LocalDate longUntil,
            String q,
            Collection<Long> includeUserIds,
            Collection<Long> excludeUserIds,
            Collection<Long> storeOwnerIds,
            boolean bindStoreOwnerIds
    ) {
        query.setParameter("today", today);
        query.setParameter("monthlyUntil", monthlyUntil);
        query.setParameter("longUntil", longUntil);
        query.setParameter("q", q == null ? "" : q);
        if (includeUserIds != null) {
            query.setParameter("includeUserIds", includeUserIds);
        }
        if (excludeUserIds != null) {
            query.setParameter("excludeUserIds", excludeUserIds);
        }
        if (bindStoreOwnerIds && storeOwnerIds != null && !storeOwnerIds.isEmpty()) {
            query.setParameter("storeOwnerIds", storeOwnerIds);
        }
    }

    public static String normalizeField(String sortField) {
        if (sortField == null) {
            return "endDate";
        }
        return switch (sortField.trim()) {
            case "name", "category", "plan", "endDate", "daysLeft", "lastNotifiedAt" -> sortField.trim();
            default -> "endDate";
        };
    }

    public static boolean ascending(String direction) {
        return direction == null || !"desc".equals(direction.trim().toLowerCase(Locale.ROOT));
    }
}
