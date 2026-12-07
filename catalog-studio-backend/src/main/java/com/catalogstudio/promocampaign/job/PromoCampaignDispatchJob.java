package com.catalogstudio.promocampaign.job;

import com.catalogstudio.promocampaign.service.PromoCampaignLodgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PromoCampaignDispatchJob {

    private final PromoCampaignLodgeService lodgeService;

    @Value("${catalogstudio.promo-campaign.batch-size:5}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${catalogstudio.promo-campaign.dispatch-delay-ms:90000}")
    public void dispatch() {
        try {
            int size = Math.min(Math.max(batchSize, 1), 10);
            int processed = lodgeService.processDueSchedules(size);
            if (processed > 0) {
                log.info("Promo campaign dispatch processed {} wave(s) (batchSize={})", processed, size);
            }
        } catch (RuntimeException ex) {
            log.warn("Promo campaign dispatch failed: {}", ex.toString());
        }
    }
}
