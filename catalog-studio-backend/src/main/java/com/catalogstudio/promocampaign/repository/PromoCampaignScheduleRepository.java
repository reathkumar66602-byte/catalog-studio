package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.ScheduleStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignSchedule;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromoCampaignScheduleRepository extends JpaRepository<PromoCampaignSchedule, Long> {

    Optional<PromoCampaignSchedule> findByUuid(UUID uuid);

    List<PromoCampaignSchedule> findByRequest_IdOrderByWaveIndexAsc(Long requestId);

    long countByRequest_IdAndStatusNot(Long requestId, ScheduleStatus status);

    @Query("""
            select s from PromoCampaignSchedule s
            join fetch s.request r
            where s.status = :status and s.runAt <= :now
            order by s.runAt asc
            """)
    List<PromoCampaignSchedule> findDue(
            @Param("status") ScheduleStatus status,
            @Param("now") Instant now);

    /**
     * Waves published to RabbitMQ but never finalized (listener dropped payload / worker crash).
     * Safe to re-queue: delivery logs are idempotent per schedule+user+channel.
     */
    @Query("""
            select s from PromoCampaignSchedule s
            join fetch s.request r
            where s.status = :status
              and s.sentCount = 0
              and s.failedCount = 0
              and s.lastError like 'queued:%'
              and s.startedAt is not null
              and s.startedAt <= :staleBefore
            order by s.startedAt asc
            """)
    List<PromoCampaignSchedule> findStuckQueued(
            @Param("status") ScheduleStatus status,
            @Param("staleBefore") Instant staleBefore);
}
