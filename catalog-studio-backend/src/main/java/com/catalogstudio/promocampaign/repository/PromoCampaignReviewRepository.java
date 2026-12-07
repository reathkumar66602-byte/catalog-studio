package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignReview;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignReviewRepository extends JpaRepository<PromoCampaignReview, Long> {
    List<PromoCampaignReview> findByRequest_IdOrderByCreatedAtDesc(Long requestId);
}
