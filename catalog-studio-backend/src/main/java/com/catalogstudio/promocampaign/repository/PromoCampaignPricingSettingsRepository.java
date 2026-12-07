package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignPricingSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignPricingSettingsRepository
        extends JpaRepository<PromoCampaignPricingSettings, Long> {

    Optional<PromoCampaignPricingSettings> findFirstByActiveTrueOrderByUpdatedAtDescIdDesc();
}
