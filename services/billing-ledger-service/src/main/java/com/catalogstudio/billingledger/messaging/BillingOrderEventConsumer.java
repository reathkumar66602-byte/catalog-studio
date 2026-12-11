package com.catalogstudio.billingledger.messaging;

import com.catalogstudio.events.supplier.WholesaleOrderLifecycleEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumes order lifecycle events asynchronously from RabbitMQ so heavy GST reporting,
 * ledger projections, and future e-Invoice/e-Way Bill generation never block Live Stock.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "catalogstudio.billing-ledger.messaging-enabled", havingValue = "true", matchIfMissing = true)
public class BillingOrderEventConsumer {

    @RabbitListener(queues = BillingRabbitConfig.QUEUE_BILLING_ORDERS)
    public void onOrderLifecycle(WholesaleOrderLifecycleEvent event) {
        if (event == null) {
            return;
        }
        log.info("BillingLedger received order event type={} order={} store={} ownerUserId={} grandTotal={}",
                event.type(), event.orderNumber(), event.storeName(), event.storeOwnerUserId(), event.grandTotal());
    }
}
