package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * Encrypts leftover plaintext PAN, bank, and refund-account values after startup.
 * Failures are logged without field values so a single bad row cannot block boot.
 */
@Slf4j
@Component
@Order(50)
@RequiredArgsConstructor
public class StoreFieldBackfillJob implements ApplicationRunner {

    private final WholesaleStoreRepository storeRepository;
    private final WholesaleOrderRepository orderRepository;
    private final PlatformTransactionManager transactionManager;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int stores = backfillStores();
            int orders = backfillOrders();
            if (stores > 0 || orders > 0) {
                log.info("Store field encryption backfill updated {} store(s) and {} order(s)", stores, orders);
            }
        } catch (Exception ex) {
            log.warn("Store field encryption backfill skipped: {}", ex.toString());
        }
    }

    private int backfillStores() {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        int updated = 0;
        int page = 0;
        Page<WholesaleStore> batch;
        do {
            batch = storeRepository.findPlaintextSensitive(PageRequest.of(0, 100));
            for (WholesaleStore store : batch) {
                boolean changed = needsProtect(store.storedPan()) || needsProtect(store.storedBankAccountNumber());
                if (!changed) {
                    continue;
                }
                transactionTemplate.executeWithoutResult(status -> {
                    WholesaleStore locked = storeRepository.findById(store.getId()).orElse(null);
                    if (locked == null) {
                        return;
                    }
                    locked.sealSensitiveFields();
                    storeRepository.saveAndFlush(locked);
                });
                updated++;
            }
            if (batch.isEmpty()) {
                break;
            }
            page++;
            if (page > 500) {
                break;
            }
        } while (true);
        return updated;
    }

    private int backfillOrders() {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        int updated = 0;
        int page = 0;
        Page<WholesaleOrder> batch;
        do {
            batch = orderRepository.findPlaintextRefundAccounts(PageRequest.of(0, 100));
            for (WholesaleOrder order : batch) {
                if (!needsProtect(order.storedRefundBankAccountNumber())) {
                    continue;
                }
                transactionTemplate.executeWithoutResult(status -> {
                    WholesaleOrder locked = orderRepository.findById(order.getId()).orElse(null);
                    if (locked == null || !needsProtect(locked.storedRefundBankAccountNumber())) {
                        return;
                    }
                    locked.sealRefundBankAccount();
                    orderRepository.saveAndFlush(locked);
                });
                updated++;
            }
            if (batch.isEmpty()) {
                break;
            }
            page++;
            if (page > 2000) {
                break;
            }
        } while (true);
        return updated;
    }

    private static boolean needsProtect(String stored) {
        return StringUtils.hasText(stored) && !StoreFieldCrypto.encrypted(stored);
    }
}
