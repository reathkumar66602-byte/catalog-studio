package com.catalogstudio.consent.repository;

import com.catalogstudio.consent.entity.MarketingConsent;
import com.catalogstudio.consent.entity.MarketingConsent.Channel;
import com.catalogstudio.consent.entity.MarketingConsent.Status;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketingConsentRepository extends JpaRepository<MarketingConsent, Long> {

    List<MarketingConsent> findByUser_IdOrderByChannelAsc(Long userId);

    Optional<MarketingConsent> findByUser_IdAndChannel(Long userId, Channel channel);

    boolean existsByUser_IdAndChannelAndStatus(Long userId, Channel channel, Status status);
}
