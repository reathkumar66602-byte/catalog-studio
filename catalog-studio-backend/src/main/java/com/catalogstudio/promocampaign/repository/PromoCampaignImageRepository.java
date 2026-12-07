package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignImage;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignImageRepository extends JpaRepository<PromoCampaignImage, Long> {

    List<PromoCampaignImage> findByRequest_IdOrderBySortOrderAscIdAsc(Long requestId);

    long countByRequest_Id(Long requestId);

    Optional<PromoCampaignImage> findByUuidAndRequest_Id(UUID uuid, Long requestId);
}
