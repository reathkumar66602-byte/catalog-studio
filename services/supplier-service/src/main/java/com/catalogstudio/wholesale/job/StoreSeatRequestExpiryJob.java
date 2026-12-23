package com.catalogstudio.wholesale.job;

import com.catalogstudio.wholesale.service.WholesaleStoreSeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StoreSeatRequestExpiryJob {

    private final WholesaleStoreSeatService seatService;

    @Scheduled(fixedDelayString = "${catalogstudio.store-seats.expiry-poll-ms:300000}", initialDelayString = "60000")
    public void expire() {
        try {
            int expired = seatService.expireStalePaymentLinks();
            if (expired > 0) {
                log.info("Expired {} unpaid extra-seat payment links", expired);
            }
        } catch (RuntimeException ex) {
            log.warn("Store seat request expiry job failed: {}", ex.toString());
        }
    }
}
