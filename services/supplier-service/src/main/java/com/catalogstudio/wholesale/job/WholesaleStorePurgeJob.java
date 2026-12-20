package com.catalogstudio.wholesale.job;

import com.catalogstudio.storage.StorageService;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleProduct;
import com.catalogstudio.wholesale.entity.WholesaleProductImage;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleCouponRedemptionRepository;
import com.catalogstudio.wholesale.repository.WholesaleCouponRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductImageRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Promotes CLOSING stores past the 3-day window to PENDING_PURGE, then hard-deletes
 * stores whose purge_after has passed (including related data + storage objects).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WholesaleStorePurgeJob {

    private final WholesaleStoreRepository storeRepository;
    private final WholesaleOrderRepository orderRepository;
    private final WholesaleOrderItemRepository orderItemRepository;
    private final WholesaleCouponRepository couponRepository;
    private final WholesaleCouponRedemptionRepository redemptionRepository;
    private final WholesaleProductRepository productRepository;
    private final WholesaleProductImageRepository imageRepository;
    private final StorageService storageService;

    @Scheduled(cron = "${catalogstudio.wholesale.store-purge-cron:0 30 4 * * *}")
    @Transactional
    public void run() {
        Instant now = Instant.now();
        promoteClosing(now);
        purgeDue(now);
    }

    private void promoteClosing(Instant now) {
        int promoted = 0;
        for (int i = 0; i < 10; i++) {
            List<WholesaleStore> batch = storeRepository.findClosingPastVisibility(now, PageRequest.of(0, 50));
            if (batch.isEmpty()) {
                break;
            }
            for (WholesaleStore store : batch) {
                store.setStatus(WholesaleStore.Status.PENDING_PURGE);
                storeRepository.save(store);
                promoted++;
            }
            storeRepository.flush();
        }
        if (promoted > 0) {
            log.info("Promoted {} stores from CLOSING to PENDING_PURGE", promoted);
        }
    }

    private void purgeDue(Instant now) {
        int purged = 0;
        for (int i = 0; i < 5; i++) {
            List<WholesaleStore> batch = storeRepository.findDueForPurge(now, PageRequest.of(0, 10));
            if (batch.isEmpty()) {
                break;
            }
            for (WholesaleStore store : batch) {
                purgeStore(store);
                purged++;
            }
        }
        if (purged > 0) {
            log.info("Hard-purged {} wholesale stores past retention", purged);
        }
    }

    private void purgeStore(WholesaleStore store) {
        Long storeId = store.getId();

        // Coupon redemptions are ON DELETE RESTRICT on coupon_id — clear before coupons/orders cascade.
        List<WholesaleOrder> orders = orderRepository.findByStoreId(storeId, PageRequest.of(0, 500)).getContent();
        while (!orders.isEmpty()) {
            for (WholesaleOrder order : orders) {
                if (StringUtils.hasText(order.getBillPdfStorageKey())) {
                    safeDeleteStorage(order.getBillPdfStorageKey());
                }
                redemptionRepository.deleteByOrderId(order.getId());
                orderItemRepository.deleteByOrderId(order.getId());
                orderRepository.delete(order);
            }
            orderRepository.flush();
            orders = orderRepository.findByStoreId(storeId, PageRequest.of(0, 500)).getContent();
        }

        List<Long> couponIds = couponRepository.findByStoreIdOrderByCreatedAtDesc(storeId).stream()
                .map(c -> c.getId())
                .toList();
        for (Long couponId : couponIds) {
            redemptionRepository.deleteByCouponId(couponId);
        }
        couponRepository.deleteAll(couponRepository.findByStoreIdOrderByCreatedAtDesc(storeId));

        List<WholesaleProduct> products = productRepository.findByStoreId(storeId, PageRequest.of(0, 200)).getContent();
        while (!products.isEmpty()) {
            for (WholesaleProduct product : products) {
                List<WholesaleProductImage> images =
                        imageRepository.findByProductIdOrderBySortOrderAscIdAsc(product.getId());
                for (WholesaleProductImage image : images) {
                    if (StringUtils.hasText(image.getStorageKey())) {
                        safeDeleteStorage(image.getStorageKey());
                    }
                }
                imageRepository.deleteAll(images);
                productRepository.delete(product);
            }
            productRepository.flush();
            products = productRepository.findByStoreId(storeId, PageRequest.of(0, 200)).getContent();
        }

        storeRepository.delete(store);
        storeRepository.flush();
        log.info("Purged wholesale store id={} name={}", storeId, store.getStoreName());
    }

    private void safeDeleteStorage(String key) {
        try {
            storageService.delete(key);
        } catch (RuntimeException ex) {
            log.warn("Could not delete storage object {}: {}", key, ex.toString());
        }
    }
}
