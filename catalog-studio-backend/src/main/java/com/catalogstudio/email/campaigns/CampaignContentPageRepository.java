package com.catalogstudio.email.campaigns;

import com.catalogstudio.email.campaigns.entity.CampaignContentPage;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampaignContentPageRepository extends JpaRepository<CampaignContentPage, Long> {
    Optional<CampaignContentPage> findByToken(UUID token);

    long deleteByExpiresAtBefore(Instant cutoff);
}
