package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignRequestRepository extends JpaRepository<PromoCampaignRequest, Long> {

    Optional<PromoCampaignRequest> findByUuid(UUID uuid);

    List<PromoCampaignRequest> findByRequester_IdOrderByCreatedAtDesc(Long requesterUserId);

    List<PromoCampaignRequest> findByStatusInOrderByCreatedAtDesc(Collection<RequestStatus> statuses);

    List<PromoCampaignRequest> findTop100ByOrderByCreatedAtDesc();
}
