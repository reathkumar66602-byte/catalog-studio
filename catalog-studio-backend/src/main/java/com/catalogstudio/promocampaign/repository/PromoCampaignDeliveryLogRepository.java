package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignDeliveryLog;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignDeliveryLogRepository extends JpaRepository<PromoCampaignDeliveryLog, Long> {
    Optional<PromoCampaignDeliveryLog> findByIdempotencyKey(String idempotencyKey);
    List<PromoCampaignDeliveryLog> findByRecipient_IdOrderByCreatedAtAsc(Long recipientId);
    List<PromoCampaignDeliveryLog> findByRecipient_Request_Id(Long requestId);
}
