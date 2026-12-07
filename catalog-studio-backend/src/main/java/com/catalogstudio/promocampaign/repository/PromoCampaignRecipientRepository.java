package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignRecipient;
import com.catalogstudio.promocampaign.entity.PromoCampaignRecipient.Status;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignRecipientRepository extends JpaRepository<PromoCampaignRecipient, Long> {
    Optional<PromoCampaignRecipient> findByUuid(UUID uuid);
    Optional<PromoCampaignRecipient> findBySchedule_IdAndUser_Id(Long scheduleId, Long userId);
    long countByRequest_Id(Long requestId);
    long countByRequest_IdAndStatus(Long requestId, Status status);
    long countBySchedule_IdAndStatus(Long scheduleId, Status status);
    long countBySchedule_Id(Long scheduleId);
    List<PromoCampaignRecipient> findBySchedule_IdAndStatusOrderByIdAsc(
            Long scheduleId, Status status, Pageable pageable);
}
