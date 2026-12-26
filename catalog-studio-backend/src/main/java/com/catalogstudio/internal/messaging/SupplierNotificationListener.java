package com.catalogstudio.internal.messaging;

import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.events.CatalogStudioExchanges;
import com.catalogstudio.events.supplier.WholesaleInventoryEvent;
import com.catalogstudio.events.supplier.WholesaleOrderLifecycleEvent;
import com.catalogstudio.events.supplier.WholesaleOtpEmailEvent;
import com.catalogstudio.notification.service.PushSubscriptionService;
import com.catalogstudio.notification.service.UserNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "catalogstudio.messaging.enabled", havingValue = "true")
public class SupplierNotificationListener {

    private final MailDispatchService mailDispatchService;
    private final UserNotificationService userNotificationService;
    private final ObjectMapper objectMapper;

    /**
     * The queue carries several payload types (order lifecycle, inventory events, OTP email, store created).
     * The parameter is untyped so the JSON converter may hand us either a typed record or a {@code LinkedHashMap}.
     */
    @RabbitListener(queues = CatalogStudioExchanges.QUEUE_PLATFORM_SUPPLIER_NOTIFICATIONS)
    public void onSupplierEvent(Object payload) {
        if (payload == null) {
            return;
        }
        if (payload instanceof WholesaleOtpEmailEvent otp) {
            onOtpEmail(otp);
            return;
        }
        if (payload instanceof WholesaleOrderLifecycleEvent lifecycle) {
            onOrderLifecycle(lifecycle);
            return;
        }
        if (payload instanceof WholesaleInventoryEvent inventory) {
            onInventoryEvent(inventory);
            return;
        }
        if (payload instanceof Map<?, ?> map) {
            Object type = map.get("type");
            try {
                if (WholesaleOtpEmailEvent.TYPE.equals(type)) {
                    onOtpEmail(otpFromMap(map));
                } else if (type != null && map.containsKey("orderId")) {
                    onOrderLifecycle(objectMapper.convertValue(map, WholesaleOrderLifecycleEvent.class));
                } else if (type != null && map.containsKey("productId")) {
                    onInventoryEvent(objectMapper.convertValue(map, WholesaleInventoryEvent.class));
                } else {
                    log.debug("Ignoring supplier queue message type={}", type);
                }
            } catch (IllegalArgumentException ex) {
                log.warn("Could not read supplier queue message type={}: {}", type, ex.toString());
            }
            return;
        }
        log.debug("Ignoring supplier queue payload {}", payload.getClass().getName());
    }

    private void onOtpEmail(WholesaleOtpEmailEvent event) {
        if (event == null || !StringUtils.hasText(event.email()) || !StringUtils.hasText(event.code())) {
            return;
        }
        String context = StringUtils.hasText(event.contextLabel()) ? event.contextLabel() : "your Catalog Studio account";
        String subject = "Your Catalog Studio verification code";
        String html = """
                <p>Your verification code for <strong>%s</strong> is:</p>
                <p style="font-size:24px;letter-spacing:4px"><strong>%s</strong></p>
                <p>This code expires in 10 minutes. If you did not request it, ignore this email.</p>
                """.formatted(escape(context), escape(event.code()));
        String text = "Your verification code for " + context + " is " + event.code()
                + ". It expires in 10 minutes.";
        try {
            mailDispatchService.sendHtml(event.email().trim(), subject, html, text);
        } catch (Exception ex) {
            log.warn("Failed to email wholesale OTP: {}", ex.toString());
        }
    }

    private void onOrderLifecycle(WholesaleOrderLifecycleEvent event) {
        if (event == null || !StringUtils.hasText(event.type())) {
            return;
        }
        String orderNo = StringUtils.hasText(event.orderNumber()) ? event.orderNumber() : "Order";
        String storeName = StringUtils.hasText(event.storeName()) ? event.storeName() : "your supplier";
        String buyerName = StringUtils.hasText(event.buyerName()) ? event.buyerName() : "A buyer";
        String amountText = formatInr(event.grandTotal());
        String orderKey = event.orderId() == null ? orderNo : event.orderId().toString();

        switch (event.type()) {
            case WholesaleOrderLifecycleEvent.PLACED -> {
                String title = "New store order " + orderNo + (amountText.isEmpty() ? "" : " · " + amountText);
                String body = buyerName + " placed an order on " + storeName + ". Tap to accept or generate bill.";
                for (Long recipient : resolveStoreRecipients(event)) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_ORDER_RECEIVED,
                            title,
                            body,
                            "/supplier/orders",
                            "ord:placed:" + orderKey + ":" + recipient);
                }
            }
            case WholesaleOrderLifecycleEvent.PAYMENT_SUBMITTED -> {
                String title = "Payment submitted for " + orderNo;
                String body = buyerName + " submitted payment proof on " + storeName + ". Order is ready for dispatch.";
                for (Long recipient : resolveStoreRecipients(event)) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_ORDER_RECEIVED,
                            title,
                            body,
                            "/supplier/orders",
                            "ord:pay:" + orderKey + ":" + recipient);
                }
            }
            case WholesaleOrderLifecycleEvent.RETURN_REQUESTED, WholesaleOrderLifecycleEvent.EXCHANGE_REQUESTED -> {
                boolean isExchange = WholesaleOrderLifecycleEvent.EXCHANGE_REQUESTED.equals(event.type());
                String title = (isExchange ? "Exchange" : "Return") + " requested for " + orderNo;
                String body = buyerName + " requested a " + (isExchange ? "exchange" : "return")
                        + (StringUtils.hasText(event.detail()) ? " — " + event.detail() : ".");
                for (Long recipient : resolveStoreRecipients(event)) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_ORDER_RECEIVED,
                            title,
                            body,
                            "/supplier/orders",
                            "ord:retreq:" + event.type().toLowerCase() + ":" + orderKey + ":" + recipient);
                }
            }
            case WholesaleOrderLifecycleEvent.ACCEPTED, WholesaleOrderLifecycleEvent.BILL_READY -> {
                sendBillEmailIfApplicable(event, storeName);
                if (event.buyerUserId() != null) {
                    String title = "Order " + orderNo + " accepted & invoice ready";
                    String body = storeName + " confirmed your order"
                            + (amountText.isEmpty() ? "." : " (" + amountText + ").") + " Tap to view bill & pay.";
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            title,
                            body,
                            "/live-stock/orders",
                            "ord:accepted:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.REJECTED -> {
                if (event.buyerUserId() != null) {
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Order " + orderNo + " was declined",
                            storeName + " could not accept this order. Tap to view details.",
                            "/live-stock/orders",
                            "ord:rejected:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.DISPATCHED -> {
                if (event.buyerUserId() != null) {
                    String body = storeName + " dispatched your order"
                            + (StringUtils.hasText(event.detail()) ? " via " + event.detail() : "") + ".";
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Order " + orderNo + " dispatched",
                            body,
                            "/live-stock/orders",
                            "ord:dispatched:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.FULFILLED -> {
                if (event.buyerUserId() != null) {
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Order " + orderNo + " completed",
                            "Your order from " + storeName + " has been marked fulfilled.",
                            "/live-stock/orders",
                            "ord:fulfilled:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.RETURN_RECEIVED -> {
                if (event.buyerUserId() != null) {
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Returned parcel received for " + orderNo,
                            storeName + " received your parcel and started product verification.",
                            "/live-stock/orders",
                            "ord:retrec:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.REFUND_INITIATED -> {
                if (event.buyerUserId() != null) {
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Refund initiated for " + orderNo,
                            storeName + " initiated your refund"
                                    + (amountText.isEmpty() ? "." : " of " + amountText + "."),
                            "/live-stock/orders",
                            "ord:refinit:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.REFUNDED -> {
                if (event.buyerUserId() != null) {
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Refund completed for " + orderNo,
                            storeName + " marked your refund"
                                    + (amountText.isEmpty() ? "" : " of " + amountText) + " as completed.",
                            "/live-stock/orders",
                            "ord:refunded:" + orderKey + ":" + event.buyerUserId());
                }
            }
            case WholesaleOrderLifecycleEvent.EXCHANGE_DISPATCHED -> {
                if (event.buyerUserId() != null) {
                    String body = storeName + " shipped your replacement parcel"
                            + (StringUtils.hasText(event.detail()) ? " via " + event.detail() : "") + ".";
                    userNotificationService.notifySafe(
                            event.buyerUserId(),
                            PushSubscriptionService.CAT_ORDER_UPDATE,
                            "Exchange dispatched for " + orderNo,
                            body,
                            "/live-stock/orders",
                            "ord:exdisp:" + orderKey + ":" + event.buyerUserId());
                }
            }
            default -> log.debug("Ignoring supplier order event type={}", event.type());
        }
    }

    private void onInventoryEvent(WholesaleInventoryEvent event) {
        if (event == null || !StringUtils.hasText(event.type())) {
            return;
        }
        String productTitle = StringUtils.hasText(event.productTitle()) ? event.productTitle() : "New product";
        String storeName = StringUtils.hasText(event.storeName()) ? event.storeName() : "Your store";
        String prodKey = event.productId() == null ? productTitle : event.productId().toString();
        Set<Long> storeRecipients = resolveInventoryStoreRecipients(event);

        switch (event.type()) {
            case WholesaleInventoryEvent.PRODUCT_ADDED -> {
                String stockPart = event.totalStock() != null ? " (" + event.totalStock() + " pcs)" : "";
                String title = "New product added to inventory";
                String body = productTitle + stockPart + " was added to " + storeName + ".";
                for (Long recipient : storeRecipients) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_INVENTORY,
                            title,
                            body,
                            "/supplier/inventory",
                            "inv:added:" + prodKey + ":" + recipient);
                }
            }
            case WholesaleInventoryEvent.PRODUCT_PUBLISHED -> {
                String pricePart = formatInr(event.minPrice());
                String stockPart = event.totalStock() != null && event.totalStock() > 0
                        ? " · " + event.totalStock() + " pcs ready"
                        : "";
                // 1) Notify store owner & active team
                for (Long recipient : storeRecipients) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_INVENTORY,
                            "Product live on Live Stock: " + productTitle,
                            storeName + " published " + productTitle
                                    + (pricePart.isEmpty() ? "" : " from " + pricePart) + stockPart + ".",
                            "/supplier/inventory",
                            "inv:pub:store:" + prodKey + ":" + recipient);
                }
                // 2) Broadcast to opted-in Live Stock buyers (paginated & preference-aware)
                String buyerDeepLink = event.productId() != null
                        ? "/live-stock/products/" + event.productId()
                        : "/live-stock";
                String buyerTitle = "New on Live Stock · " + storeName;
                String buyerBody = productTitle
                        + (pricePart.isEmpty() ? "" : " starting at " + pricePart)
                        + stockPart + ". Tap to order now.";
                userNotificationService.broadcastLiveStockNewProduct(
                        storeRecipients,
                        buyerTitle,
                        buyerBody,
                        buyerDeepLink,
                        "inv:pub:buyer:" + prodKey);
            }
            case WholesaleInventoryEvent.LOW_STOCK -> {
                String variantPart = StringUtils.hasText(event.variantLabel()) ? " (" + event.variantLabel() + ")" : "";
                int left = event.totalStock() == null ? 0 : event.totalStock();
                String title = left <= 0 ? "Out of stock: " + productTitle : "Low stock: " + productTitle;
                String body = productTitle + variantPart + " has only " + left + " pcs available in " + storeName + ".";
                // Include date bucket in dedup key so future restock + re-depletion alerts again cleanly.
                String dayBucket = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString();
                for (Long recipient : storeRecipients) {
                    userNotificationService.notifySafe(
                            recipient,
                            PushSubscriptionService.CAT_INVENTORY,
                            title,
                            body,
                            "/supplier/inventory",
                            "inv:low:" + prodKey + ":" + dayBucket + ":" + left + ":" + recipient);
                }
            }
            default -> log.debug("Ignoring inventory event type={}", event.type());
        }
    }

    private void sendBillEmailIfApplicable(WholesaleOrderLifecycleEvent event, String store) {
        if (!StringUtils.hasText(event.buyerEmail()) || !StringUtils.hasText(event.billPdfUrl())) {
            return;
        }
        String name = StringUtils.hasText(event.buyerName()) ? event.buyerName() : "there";
        String subject = "Invoice " + event.orderNumber() + " from " + store;
        String html = """
                <p>Hello %s,</p>
                <p>Your GST invoice <strong>%s</strong> from <strong>%s</strong> is ready.</p>
                <p>Grand total: <strong>INR %s</strong></p>
                <p><a href="%s">Download bill PDF</a></p>
                """.formatted(
                escape(name),
                escape(event.orderNumber()),
                escape(store),
                event.grandTotal() == null ? "0" : event.grandTotal().toPlainString(),
                escape(event.billPdfUrl()));
        String text = "Invoice " + event.orderNumber() + " from " + store + ". Download: " + event.billPdfUrl();
        try {
            mailDispatchService.sendHtml(event.buyerEmail().trim(), subject, html, text);
        } catch (Exception ex) {
            log.warn("Failed to email wholesale bill {}: {}", event.orderNumber(), ex.toString());
        }
    }

    private static Set<Long> resolveStoreRecipients(WholesaleOrderLifecycleEvent event) {
        Set<Long> ids = new LinkedHashSet<>();
        if (event.storeRecipientUserIds() != null) {
            for (Long id : event.storeRecipientUserIds()) {
                if (id != null) ids.add(id);
            }
        }
        if (event.storeOwnerUserId() != null) {
            ids.add(event.storeOwnerUserId());
        }
        return ids;
    }

    private static Set<Long> resolveInventoryStoreRecipients(WholesaleInventoryEvent event) {
        Set<Long> ids = new LinkedHashSet<>();
        if (event.storeRecipientUserIds() != null) {
            for (Long id : event.storeRecipientUserIds()) {
                if (id != null) ids.add(id);
            }
        }
        if (event.storeOwnerUserId() != null) {
            ids.add(event.storeOwnerUserId());
        }
        return ids;
    }

    private static String formatInr(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return "";
        }
        return "₹" + amount.stripTrailingZeros().toPlainString();
    }

    private static WholesaleOtpEmailEvent otpFromMap(Map<?, ?> map) {
        return new WholesaleOtpEmailEvent(
                WholesaleOtpEmailEvent.TYPE,
                text(map.get("email")),
                text(map.get("purpose")),
                text(map.get("code")),
                text(map.get("contextLabel")),
                null,
                null);
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
