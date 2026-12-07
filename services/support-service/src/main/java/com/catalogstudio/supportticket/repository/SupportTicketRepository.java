package com.catalogstudio.supportticket.repository;

import com.catalogstudio.supportticket.entity.SupportTicket;
import java.util.*;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.catalogstudio.supportticket.entity.TicketStatus;
import com.catalogstudio.supportticket.entity.TicketPriority;
import java.time.Instant;
import java.util.Collection;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    Optional<SupportTicket> findByUuidAndDeletedAtIsNull(UUID uuid);
    Optional<SupportTicket> findByTicketNumberAndDeletedAtIsNull(String ticketNumber);
    boolean existsByTicketNumber(String ticketNumber);

    @Query("""
            select t from SupportTicket t
            where t.deletedAt is null
              and t.customerUserId = :customerId
              and (:status is null or t.status = :status)
              and (:q is null or lower(t.subject) like lower(concat('%', cast(:q as string), '%'))
                   or lower(t.ticketNumber) like lower(concat('%', cast(:q as string), '%'))
                   or lower(t.description) like lower(concat('%', cast(:q as string), '%')))
            """ )
    Page<SupportTicket> searchCustomerTickets(
            @Param("customerId") Long customerId,
            @Param("status") TicketStatus status,
            @Param("q") String q,
            Pageable pageable);

    /**
     * Optional filters use int flags (0=off, 1=on) instead of nullable JDBC params.
     * Postgres cannot infer types for unbound null Instant/String in {@code :param is null}.
     */
    @Query("""
            select t from SupportTicket t
            left join t.category c
            where t.deletedAt is null
              and (:statusMode = 0 or t.status = :status)
              and (:priorityMode = 0 or t.priority = :priority)
              and (:categoryMode = 0 or c.id = :categoryId)
              and (:assigneeMode = 0 or t.assignedAdminUserId = :assigneeId)
              and (:fromMode = 0 or t.createdAt >= :from)
              and (:toMode = 0 or t.createdAt <= :to)
              and (
                    :slaMode = 0
                 or t.slaBreachedAt is not null
                 or (t.slaDeadlineAt is not null and t.slaDeadlineAt < :now
                     and t.status not in (com.catalogstudio.supportticket.entity.TicketStatus.RESOLVED,
                                          com.catalogstudio.supportticket.entity.TicketStatus.CLOSED))
              )
              and (:qMode = 0 or lower(t.subject) like lower(concat('%', cast(:q as string), '%'))
                   or lower(t.ticketNumber) like lower(concat('%', cast(:q as string), '%'))
                   or lower(t.customerEmail) like lower(concat('%', cast(:q as string), '%'))
                   or lower(coalesce(t.customerName, '')) like lower(concat('%', cast(:q as string), '%')))
            """ )
    Page<SupportTicket> searchAdminTickets(
            @Param("statusMode") int statusMode,
            @Param("status") TicketStatus status,
            @Param("priorityMode") int priorityMode,
            @Param("priority") TicketPriority priority,
            @Param("categoryMode") int categoryMode,
            @Param("categoryId") Long categoryId,
            @Param("assigneeMode") int assigneeMode,
            @Param("assigneeId") Long assigneeId,
            @Param("fromMode") int fromMode,
            @Param("from") Instant from,
            @Param("toMode") int toMode,
            @Param("to") Instant to,
            @Param("slaMode") int slaMode,
            @Param("now") Instant now,
            @Param("qMode") int qMode,
            @Param("q") String q,
            Pageable pageable);

    long countByDeletedAtIsNull();
    long countByDeletedAtIsNullAndStatus(TicketStatus status);
    long countByDeletedAtIsNullAndAssignedAdminUserIdIsNullAndStatusIn(Collection<TicketStatus> statuses);

    @Query("""
            select count(t) from SupportTicket t
            where t.deletedAt is null
              and t.status not in (com.catalogstudio.supportticket.entity.TicketStatus.RESOLVED,
                                   com.catalogstudio.supportticket.entity.TicketStatus.CLOSED)
              and t.slaDeadlineAt is not null
              and t.slaDeadlineAt < :now
            """)
    long countSlaBreached(@Param("now") Instant now);

    @Query("""
            select t from SupportTicket t
            where t.deletedAt is null
              and t.status not in (com.catalogstudio.supportticket.entity.TicketStatus.RESOLVED,
                                   com.catalogstudio.supportticket.entity.TicketStatus.CLOSED)
              and t.slaDeadlineAt is not null
              and (
                    (t.slaWarnedAt is null and t.slaDeadlineAt <= :warnBefore)
                 or (t.slaBreachedAt is null and t.slaDeadlineAt < :now)
              )
            """)
    List<SupportTicket> findTicketsNeedingSlaAttention(
            @Param("now") Instant now,
            @Param("warnBefore") Instant warnBefore);

}
