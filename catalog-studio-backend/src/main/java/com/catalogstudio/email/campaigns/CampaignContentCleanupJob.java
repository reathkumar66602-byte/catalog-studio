package com.catalogstudio.email.campaigns;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CampaignContentCleanupJob {

    private final ZohoCampaignsSendService sendService;

    @Scheduled(fixedDelayString = "${catalogstudio.campaign.content-cleanup-ms:3600000}")
    public void purge() {
        sendService.purgeExpired();
    }
}
