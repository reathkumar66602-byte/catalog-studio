package com.catalogstudio.marketplace.service;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.inventory.event.InventoryStockChangedEvent;
import com.catalogstudio.marketplace.client.AmazonSpApiClient;
import com.catalogstudio.marketplace.client.FlipkartSellerApiClient;
import com.catalogstudio.marketplace.client.MyntraApiClient;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
import com.catalogstudio.marketplace.meesho.MeeshoStockUpdate;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

/**
 * Company-standard multi-channel inventory: one CS warehouse qty fans out to every
 * connected marketplace (Meesho, Amazon, Flipkart, Myntra) after any stock change —
 * including Flipkart/Amazon/Myntra/Meesho order reserve, sale, cancel, return, or
 * manual Inventory adjust.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketplaceStockFanoutService {

    private final CatalogStudioProperties properties;
    private final MarketplaceConnectionRepository connectionRepository;
    private final MeeshoCredentialService meeshoCredentialService;
    private final MeeshoStockPushService meeshoStockPushService;
    private final AmazonCredentialService amazonCredentialService;
    private final AmazonSpApiClient amazonSpApiClient;
    private final FlipkartSellerApiClient flipkartSellerApiClient;
    private final MyntraApiClient myntraApiClient;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStockChanged(InventoryStockChangedEvent event) {
        if (event == null || event.userId() == null || !StringUtils.hasText(event.sku())) {
            return;
        }
        // Reuse Meesho flag as the global auto-push switch (default true).
        if (properties.oms() != null
                && properties.oms().meesho() != null
                && !properties.oms().meesho().pushStockOnChange()) {
            return;
        }

        Long userId = event.userId();
        String sku = event.sku().trim();
        int available = Math.max(0, event.available());
        List<MeeshoStockUpdate> updates = List.of(new MeeshoStockUpdate(sku, available));

        pushMeesho(userId, sku, available);
        pushAmazon(userId, updates);
        pushFlipkart(userId, updates);
        pushMyntra(userId, updates);
    }

    private void pushMeesho(Long userId, String sku, int available) {
        boolean userConnected = meeshoCredentialService.hasUserConnection(userId);
        boolean propertyShop = properties.oms() != null
                && properties.oms().meesho() != null
                && properties.oms().meesho().enabled()
                && properties.oms().meesho().preferPropertyCredentials();
        if (!userConnected && !propertyShop) {
            return;
        }
        try {
            meeshoStockPushService.pushSku(userId, sku, available, null);
        } catch (Exception ex) {
            log.warn("Fan-out Meesho stock failed user={} sku={}: {}", userId, sku, ex.toString());
        }
    }

    private void pushAmazon(Long userId, List<MeeshoStockUpdate> updates) {
        if (!amazonCredentialService.canResolve(userId)) {
            return;
        }
        try {
            int pushed = amazonSpApiClient.pushStock(userId, updates);
            log.debug("Fan-out Amazon stock user={} sku={} pushed={}", userId, updates.get(0).sku(), pushed);
        } catch (Exception ex) {
            log.warn("Fan-out Amazon stock failed user={} sku={}: {}", userId, updates.get(0).sku(), ex.toString());
        }
    }

    private void pushFlipkart(Long userId, List<MeeshoStockUpdate> updates) {
        boolean userConnected = connectionRepository.findByUserIdAndMarketplace(userId, "FLIPKART")
                .filter(c -> c.getStatus() == ConnectionStatus.CONNECTED)
                .isPresent();
        if (!userConnected && !flipkartSellerApiClient.configured()) {
            return;
        }
        if (!flipkartSellerApiClient.configured()) {
            log.debug("Fan-out Flipkart skipped user={} — Seller API client not enabled yet", userId);
            return;
        }
        try {
            int pushed = flipkartSellerApiClient.pushStock(updates);
            log.debug("Fan-out Flipkart stock user={} sku={} pushed={}", userId, updates.get(0).sku(), pushed);
        } catch (Exception ex) {
            log.warn("Fan-out Flipkart stock failed user={} sku={}: {}", userId, updates.get(0).sku(), ex.toString());
        }
    }

    private void pushMyntra(Long userId, List<MeeshoStockUpdate> updates) {
        boolean userConnected = connectionRepository.findByUserIdAndMarketplace(userId, "MYNTRA")
                .filter(c -> c.getStatus() == ConnectionStatus.CONNECTED)
                .isPresent();
        boolean omsOn = properties.oms() != null
                && properties.oms().myntra() != null
                && properties.oms().myntra().enabled();
        if (!userConnected && !omsOn) {
            return;
        }
        try {
            int pushed = myntraApiClient.pushStock(userId, updates);
            log.debug("Fan-out Myntra stock user={} sku={} pushed={}", userId, updates.get(0).sku(), pushed);
        } catch (Exception ex) {
            log.warn("Fan-out Myntra stock failed user={} sku={}: {}", userId, updates.get(0).sku(), ex.toString());
        }
    }
}
