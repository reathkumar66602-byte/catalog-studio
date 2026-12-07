package com.catalogstudio.promocampaign.repository;

import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.IntervalClass;
import com.catalogstudio.promocampaign.entity.PromoCampaignRateCard;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCampaignRateCardRepository extends JpaRepository<PromoCampaignRateCard, Long> {

    Optional<PromoCampaignRateCard> findByUuid(UUID uuid);

    List<PromoCampaignRateCard> findByActiveTrueOrderByChannelAscAudienceBandAscRecurrenceCountAsc();

    Optional<PromoCampaignRateCard> findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndActiveTrue(
            Channel channel, String audienceBand, int recurrenceCount, IntervalClass intervalClass);

    Optional<PromoCampaignRateCard> findFirstByChannelAndAudienceBandAndRecurrenceCountAndIntervalClassAndVersionLabelAndActiveTrue(
            Channel channel, String audienceBand, int recurrenceCount, IntervalClass intervalClass, String versionLabel);
}
