package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignStatusEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignStatusEventRepository extends JpaRepository<PromoCampaignStatusEvent, Long> {

    List<PromoCampaignStatusEvent> findByRequest_IdOrderByCreatedAtAsc(Long requestId);
}
