package com.catalogstudio.storeseats.job;

import com.catalogstudio.storeseats.service.StoreSeatPaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StoreSeatPaymentExpiryJob {

    private final StoreSeatPaymentService paymentService;

    @Scheduled(fixedDelayString = "${catalogstudio.store-seats.expiry-poll-ms:300000}", initialDelayString = "75000")
    public void expire() {
        try {
            int expired = paymentService.expireDuePayments();
            if (expired > 0) {
                log.info("Expired {} store-seat payment links", expired);
            }
        } catch (RuntimeException ex) {
            log.warn("Store seat payment expiry job failed: {}", ex.toString());
        }
    }
}
