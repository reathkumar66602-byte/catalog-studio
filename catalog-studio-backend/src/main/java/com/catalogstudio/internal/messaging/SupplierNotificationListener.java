package com.catalogstudio.internal.messaging;

import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.events.CatalogStudioExchanges;
import com.catalogstudio.events.supplier.WholesaleOrderLifecycleEvent;
import com.catalogstudio.events.supplier.WholesaleOtpEmailEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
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

    private final ObjectMapper objectMapper;

    /**
     * The queue carries several payload types (order lifecycle, OTP email, store created). The parameter is
     * untyped so the JSON converter may hand us either a typed record or a {@code LinkedHashMap}; both are handled.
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
        if (payload instanceof Map<?, ?> map) {
            Object type = map.get("type");
            try {
                if (WholesaleOtpEmailEvent.TYPE.equals(type)) {
                    onOtpEmail(otpFromMap(map));
                } else if (type != null && map.containsKey("orderId")) {
                    onOrderLifecycle(objectMapper.convertValue(map, WholesaleOrderLifecycleEvent.class));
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

    private void onOrderLifecycle(WholesaleOrderLifecycleEvent event) {
        if (event == null) {
            return;
        }
        if (!WholesaleOrderLifecycleEvent.BILL_READY.equals(event.type())
                && !WholesaleOrderLifecycleEvent.ACCEPTED.equals(event.type())) {
            log.debug("Ignoring supplier event type={}", event.type());
            return;
        }
        if (!StringUtils.hasText(event.buyerEmail()) || !StringUtils.hasText(event.billPdfUrl())) {
            return;
        }
        String name = StringUtils.hasText(event.buyerName()) ? event.buyerName() : "there";
        String store = StringUtils.hasText(event.storeName()) ? event.storeName() : "your supplier";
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

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
