package com.catalogstudio.storeseats.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.storeseats.client.SupplierSeatClient;
import com.catalogstudio.storeseats.client.SupplierSeatClient.SeatRequestSnapshot;
import com.catalogstudio.storeseats.entity.StoreSeatPayment;
import com.catalogstudio.storeseats.repository.StoreSeatPaymentRepository;
import com.catalogstudio.subscription.payment.CashfreeClient;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import com.catalogstudio.subscription.payment.PaymentCheckoutCommand;
import com.catalogstudio.subscription.payment.PaymentGatewayService;
import com.catalogstudio.subscription.payment.PaymentProvider;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoreSeatPaymentService {

    public static final String ORDER_PREFIX = "SS-";
    private static final long EXPIRE_HOURS = 48;
    private static final DateTimeFormatter EXPIRY_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").withZone(ZoneId.of("Asia/Kolkata"));

    private final SupplierSeatClient supplierSeatClient;
    private final StoreSeatPaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PaymentGatewayService paymentGatewayService;
    private final CashfreeClient cashfreeClient;
    private final CashfreeProperties cashfreeProperties;
    private final CatalogStudioProperties properties;
    private final TemplatedEmailService templatedEmailService;

    @Transactional
    public Map<String, Object> contactStore(UUID requestId, Long adminUserId, String message) {
        SeatRequestSnapshot request = supplierSeatClient.getRequest(requestId);
        User owner = requireOwner(request.ownerUserId());
        String text = StringUtils.hasText(message)
                ? message.trim()
                : "Please reply to this email so we can confirm the extra staff seats and share a payment link.";
        sendContact(owner, request, text);
        supplierSeatClient.markContacted(requestId, adminUserId, text);
        return Map.of("sent", true, "email", owner.getEmail());
    }

    @Transactional
    public Map<String, Object> createPaymentLink(UUID requestId, Long adminUserId, BigDecimal amountInr) {
        if (amountInr == null || amountInr.compareTo(BigDecimal.ONE) < 0) {
            throw ApiException.badRequest("Enter an amount of at least ₹1");
        }
        if (!cashfreeProperties.configured()) {
            throw ApiException.badRequest("Cashfree payment gateway is not configured");
        }
        SeatRequestSnapshot request = supplierSeatClient.getRequest(requestId);
        if ("FULFILLED".equals(request.status())
                || "REJECTED".equals(request.status())
                || "EXPIRED".equals(request.status())
                || "PAID".equals(request.status())) {
            throw ApiException.badRequest("This seat request is already closed");
        }
        User owner = requireOwner(request.ownerUserId());
        String phone = digits(owner.getMobile());
        if (phone.length() != 10) {
            throw ApiException.badRequest("Store owner needs a 10-digit mobile number on the account before a payment link can be created");
        }

        for (StoreSeatPayment existing : paymentRepository.findByRequestUuidOrderByCreatedAtDesc(requestId)) {
            if (existing.getStatus() == StoreSeatPayment.Status.CREATED
                    || existing.getStatus() == StoreSeatPayment.Status.SENT) {
                existing.setStatus(StoreSeatPayment.Status.CANCELLED);
                paymentRepository.save(existing);
            }
        }

        Instant expiresAt = Instant.now().plus(EXPIRE_HOURS, ChronoUnit.HOURS);
        String orderId = ORDER_PREFIX
                + requestId.toString().replace("-", "").substring(0, 12)
                + "-"
                + Long.toString(System.currentTimeMillis(), 36);
        StoreSeatPayment payment = paymentRepository.save(StoreSeatPayment.builder()
                .requestUuid(requestId)
                .storeNumber(request.storeNumber())
                .ownerUserId(owner.getId())
                .extraSeats(request.extraSeats())
                .amountInr(amountInr)
                .orderId(orderId)
                .status(StoreSeatPayment.Status.CREATED)
                .expiresAt(expiresAt)
                .createdBy(adminUserId)
                .build());

        String origin = properties.cors().publicAppOrigin();
        String returnUrl = origin + "/supplier/seat-pay?order_id={order_id}";
        String notifyUrl = origin + "/api/v1/payments/cashfree/webhook";
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("kind", "store-seat");
        notes.put("rid", requestId.toString().replace("-", "").substring(0, 16));
        notes.put("uid", String.valueOf(owner.getId()));

        PaymentProvider.CheckoutSession session = paymentGatewayService.checkout(new PaymentCheckoutCommand(
                owner.getId(),
                "STORE_SEAT",
                amountInr,
                "INR",
                StringUtils.hasText(owner.getName()) ? owner.getName().trim() : "Catalog Studio store",
                owner.getEmail(),
                phone,
                orderId,
                returnUrl,
                notifyUrl,
                notes
        ));
        String sessionId = null;
        if (StringUtils.hasText(session.checkoutUrl()) && session.checkoutUrl().startsWith("cashfree-session:")) {
            sessionId = session.checkoutUrl().substring("cashfree-session:".length());
        }
        payment.setPaymentSessionId(sessionId);
        payment.setCheckoutUrl(session.checkoutUrl());
        payment.setStatus(StoreSeatPayment.Status.SENT);
        paymentRepository.save(payment);

        supplierSeatClient.markPaymentSent(requestId, adminUserId, amountInr, orderId, expiresAt);

        String payLink = origin + "/supplier/seat-pay?order_id=" + orderId;
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", owner.getName() == null ? "there" : owner.getName());
        vars.put("storeNumber", String.valueOf(request.storeNumber()));
        vars.put("storeName", request.storeName() == null ? "" : request.storeName());
        vars.put("extraSeats", String.valueOf(request.extraSeats()));
        vars.put("amount", amountInr.toPlainString());
        vars.put("payLink", payLink);
        vars.put("expiresAt", EXPIRY_FORMAT.format(expiresAt));
        boolean mailed = templatedEmailService.send("store-seat-payment", owner.getEmail(), vars);
        if (StringUtils.hasText(request.storeEmail())
                && !request.storeEmail().equalsIgnoreCase(owner.getEmail())) {
            templatedEmailService.send("store-seat-payment", request.storeEmail(), vars);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("payLink", payLink);
        out.put("expiresAt", expiresAt.toString());
        out.put("amountInr", amountInr);
        out.put("emailSent", mailed);
        out.put("email", owner.getEmail());
        return out;
    }

    @Transactional
    public Map<String, Object> paymentView(String orderId, Long actorUserId, boolean admin) {
        StoreSeatPayment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("Payment link not found"));
        if (!admin && !payment.getOwnerUserId().equals(actorUserId)) {
            throw ApiException.forbidden("This payment link belongs to another store");
        }
        expireIfNeeded(payment);
        return view(payment);
    }

    @Transactional
    public Map<String, Object> startCheckout(String orderId, Long actorUserId, String customerPhone) {
        StoreSeatPayment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("Payment link not found"));
        if (!payment.getOwnerUserId().equals(actorUserId)) {
            throw ApiException.forbidden("This payment link belongs to another store");
        }
        expireIfNeeded(payment);
        if (payment.getStatus() == StoreSeatPayment.Status.PAID) {
            return view(payment);
        }
        if (payment.getStatus() != StoreSeatPayment.Status.SENT && payment.getStatus() != StoreSeatPayment.Status.CREATED) {
            throw ApiException.badRequest("This payment link is no longer valid");
        }
        if (Instant.now().isAfter(payment.getExpiresAt())) {
            payment.setStatus(StoreSeatPayment.Status.EXPIRED);
            paymentRepository.save(payment);
            throw ApiException.badRequest("This payment link expired after 48 hours. Ask admin to send a new link.");
        }
        if (!StringUtils.hasText(payment.getPaymentSessionId())) {
            throw ApiException.badRequest("Payment session is missing. Ask admin to send a new link.");
        }
        return view(payment);
    }

    @Transactional
    public Map<String, Object> refreshStatus(String orderId, Long actorUserId, boolean admin) {
        StoreSeatPayment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("Payment link not found"));
        if (!admin && !payment.getOwnerUserId().equals(actorUserId)) {
            throw ApiException.forbidden("This payment link belongs to another store");
        }
        if (payment.getStatus() != StoreSeatPayment.Status.PAID) {
            JsonNode remote = cashfreeClient.fetchOrder(orderId);
            String status = remote.path("order_status").asText("");
            if ("PAID".equalsIgnoreCase(status)) {
                claimPaidWebhook(orderId, remote.path("cf_payment_id").asText(null));
                payment = paymentRepository.findByOrderId(orderId).orElse(payment);
            }
        }
        expireIfNeeded(payment);
        return view(payment);
    }

    @Transactional
    public boolean claimPaidWebhook(String orderId, String gatewayPaymentId) {
        if (!isSeatOrder(orderId)) {
            return false;
        }
        StoreSeatPayment payment = paymentRepository.lockByOrderId(orderId).orElse(null);
        if (payment == null) {
            log.warn("Store seat paid webhook: no payment for orderId={}", orderId);
            return true;
        }
        if (payment.getStatus() != StoreSeatPayment.Status.PAID) {
            payment.setStatus(StoreSeatPayment.Status.PAID);
            payment.setPaidAt(Instant.now());
            payment.setGatewayPaymentId(gatewayPaymentId);
            paymentRepository.save(payment);
        }
        supplierSeatClient.fulfill(payment.getRequestUuid(), orderId);
        return true;
    }

    public static boolean isSeatOrder(String orderId) {
        return StringUtils.hasText(orderId) && orderId.startsWith(ORDER_PREFIX);
    }

    private void sendContact(User owner, SeatRequestSnapshot request, String message) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", owner.getName() == null ? "there" : owner.getName());
        vars.put("storeNumber", String.valueOf(request.storeNumber()));
        vars.put("storeName", request.storeName() == null ? "" : request.storeName());
        vars.put("storeEmail", request.storeEmail() == null ? owner.getEmail() : request.storeEmail());
        vars.put("extraSeats", String.valueOf(request.extraSeats()));
        vars.put("message", message);
        templatedEmailService.send("store-seat-contact", owner.getEmail(), vars);
        if (StringUtils.hasText(request.storeEmail()) && !request.storeEmail().equalsIgnoreCase(owner.getEmail())) {
            templatedEmailService.send("store-seat-contact", request.storeEmail(), vars);
        }
    }

    private User requireOwner(Long ownerUserId) {
        if (ownerUserId == null) {
            throw ApiException.badRequest("Seat request is missing the store owner");
        }
        return userRepository.findById(ownerUserId)
                .orElseThrow(() -> ApiException.notFound("Store owner account not found"));
    }

    private void expireIfNeeded(StoreSeatPayment payment) {
        if ((payment.getStatus() == StoreSeatPayment.Status.SENT || payment.getStatus() == StoreSeatPayment.Status.CREATED)
                && Instant.now().isAfter(payment.getExpiresAt())) {
            payment.setStatus(StoreSeatPayment.Status.EXPIRED);
            paymentRepository.save(payment);
        }
    }

    private Map<String, Object> view(StoreSeatPayment payment) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", payment.getOrderId());
        out.put("storeNumber", payment.getStoreNumber());
        out.put("extraSeats", payment.getExtraSeats());
        out.put("amountInr", payment.getAmountInr());
        out.put("status", payment.getStatus().name());
        out.put("expiresAt", payment.getExpiresAt());
        out.put("paymentSessionId", payment.getPaymentSessionId());
        out.put("cashfreeMode", cashfreeProperties.production() ? "production" : "sandbox");
        return out;
    }

    private static String digits(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.length() > 10) {
            digits = digits.substring(digits.length() - 10);
        }
        return digits;
    }
}
