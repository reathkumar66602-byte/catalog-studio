package com.catalogstudio.storeseats.service;

import com.catalogstudio.audit.service.AuditService;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import com.catalogstudio.storeseats.client.SupplierSeatClient;
import com.catalogstudio.storeseats.client.SupplierSeatClient.SeatRequestSnapshot;
import com.catalogstudio.storeseats.client.SupplierSeatClient.StoreQuotaSnapshot;
import com.catalogstudio.storeseats.dto.SeatPaymentLinkRequest;
import com.catalogstudio.storeseats.entity.StoreSeatPayment;
import com.catalogstudio.storeseats.repository.StoreSeatPaymentRepository;
import com.catalogstudio.subscription.dto.PriceBreakdown;
import com.catalogstudio.subscription.entity.BillingSettings;
import com.catalogstudio.subscription.payment.CashfreeClient;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import com.catalogstudio.subscription.payment.PaymentCheckoutCommand;
import com.catalogstudio.subscription.payment.PaymentGatewayService;
import com.catalogstudio.subscription.payment.PaymentProvider;
import com.catalogstudio.subscription.service.BillingSettingsService;
import com.catalogstudio.subscription.service.PricingService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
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
    private static final int MIN_EXPIRE_HOURS = 1;
    private static final int MAX_EXPIRE_HOURS = 168;
    private static final int MAX_EXTRA_EMAILS = 5;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);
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
    private final BillingSettingsService billingSettingsService;
    private final PricingService pricingService;
    private final RewardCouponService rewardCouponService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public Map<String, Object> addonOffer(Long ownerUserId) {
        User actor = requireOwner(ownerUserId);
        BillingSettings billing = billingSettingsService.current();
        int extraSeats = billing.getStoreStaffAddonSeats() < 1 ? 3 : billing.getStoreStaffAddonSeats();
        BigDecimal base = billing.getStoreStaffAddonPriceInr() == null
                ? new BigDecimal("499.00")
                : billing.getStoreStaffAddonPriceInr();
        PriceBreakdown pricing = pricingService.quoteAmount(base);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name", "STORE_STAFF_ADDON");
        out.put("displayName", extraSeats + " extra store users");
        out.put("extraSeats", extraSeats);
        out.put("includedSeats", 3);
        out.put("priceInr", pricing.baseAmount());
        out.put("gstAmount", pricing.gstAmount());
        out.put("totalAmount", pricing.totalAmount());
        out.put("gstPercent", pricing.gstPercent());
        out.put("cashfreeConfigured", cashfreeProperties.configured());
        out.put("cashfreeMode", cashfreeProperties.production() ? "production" : "sandbox");
        if (actor.getRole() == User.Role.TEAM_MEMBER) {
            out.put("hasStore", false);
            out.put("canBuy", false);
            out.put("blockedReason", "Only the store owner can buy extra store users.");
            return out;
        }
        StoreQuotaSnapshot quota = null;
        try {
            quota = supplierSeatClient.findOwnerQuota(ownerUserId).orElse(null);
        } catch (ApiException ex) {
            out.put("storeError", ex.getMessage());
        }
        boolean hasStore = quota != null;
        out.put("hasStore", hasStore);
        if (quota != null) {
            out.put("storeNumber", quota.storeNumber());
            out.put("storeName", quota.storeName());
            out.put("staffSeatLimit", quota.staffSeatLimit());
            out.put("staffUsed", quota.staffUsed());
            out.put("staffRemaining", quota.staffRemaining());
        }
        out.put("canBuy", false);
        if (out.get("storeError") != null) {
            out.put("blockedReason", String.valueOf(out.get("storeError")));
        } else if (!hasStore) {
            out.put("blockedReason", "Open a wholesale store first. Supplier and BUSINESS plans include 3 store users.");
        } else {
            out.put("blockedReason", "Extra store users are requested from Store team. Admin will share a payment link.");
        }
        return out;
    }

    @Transactional
    public Map<String, Object> checkoutAddon(Long ownerUserId) {
        throw ApiException.badRequest(
                "Extra store users are requested from Store team. Admin will share a payment link.");
    }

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
        return createPaymentLink(
                requestId,
                adminUserId,
                new SeatPaymentLinkRequest(amountInr, null, (int) EXPIRE_HOURS, true, true, List.of()));
    }

    @Transactional
    public Map<String, Object> createPaymentLink(UUID requestId, Long adminUserId, SeatPaymentLinkRequest body) {
        BigDecimal amountInr = body == null ? null : body.amountInr();
        if (amountInr == null || amountInr.compareTo(BigDecimal.ONE) < 0) {
            throw ApiException.badRequest("Enter an amount of at least ₹1");
        }
        if (!cashfreeProperties.configured()) {
            throw ApiException.badRequest("Cashfree payment gateway is not configured");
        }
        int expiryHours = body.expiryHours() == null ? (int) EXPIRE_HOURS : body.expiryHours();
        if (expiryHours < MIN_EXPIRE_HOURS || expiryHours > MAX_EXPIRE_HOURS) {
            throw ApiException.badRequest("Payment link expiry must be between 1 and 168 hours");
        }
        String mailDescription = plainText(body.mailDescription());
        if (!StringUtils.hasText(mailDescription)) {
            mailDescription = "Please pay the amount below so we can add the extra staff users to your store.";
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
        List<String> recipients = resolveRecipients(owner, request, body);

        for (StoreSeatPayment existing : paymentRepository.findByRequestUuidOrderByCreatedAtDesc(requestId)) {
            if (existing.getStatus() == StoreSeatPayment.Status.CREATED
                    || existing.getStatus() == StoreSeatPayment.Status.SENT) {
                existing.setStatus(StoreSeatPayment.Status.CANCELLED);
                paymentRepository.save(existing);
                releaseCouponIfAny(existing);
            }
        }

        Instant expiresAt = Instant.now().plus(expiryHours, ChronoUnit.HOURS);
        String orderId = ORDER_PREFIX
                + requestId.toString().replace("-", "").substring(0, 12)
                + "-"
                + Long.toString(System.currentTimeMillis(), 36);
        StoreSeatPayment payment = paymentRepository.save(StoreSeatPayment.builder()
                .kind(StoreSeatPayment.Kind.REQUEST)
                .requestUuid(requestId)
                .storeNumber(request.storeNumber())
                .ownerUserId(owner.getId())
                .extraSeats(request.extraSeats())
                .baseAmountInr(amountInr)
                .amountInr(amountInr)
                .discountAmount(BigDecimal.ZERO)
                .orderId(orderId)
                .status(StoreSeatPayment.Status.CREATED)
                .expiresAt(expiresAt)
                .mailDescription(mailDescription)
                .recipientEmails(String.join(",", recipients))
                .expiryHours(expiryHours)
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
        vars.put("message", mailDescription);
        boolean mailed = false;
        for (String recipient : recipients) {
            mailed = templatedEmailService.send("store-seat-payment", recipient, vars) || mailed;
        }

        audit(adminUserId, "STORE_SEAT_PAYMENT_LINK_SENT", requestId.toString(), Map.of(
                "storeNumber", request.storeNumber(),
                "amountInr", amountInr,
                "expiryHours", expiryHours,
                "orderId", orderId,
                "recipients", recipients
        ));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("payLink", payLink);
        out.put("expiresAt", expiresAt.toString());
        out.put("amountInr", amountInr);
        out.put("emailSent", mailed);
        out.put("email", recipients.isEmpty() ? owner.getEmail() : recipients.get(0));
        out.put("recipients", recipients);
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
        return startCheckout(orderId, actorUserId, customerPhone, null);
    }

    @Transactional
    public Map<String, Object> startCheckout(String orderId, Long actorUserId, String customerPhone, String rawCouponCode) {
        StoreSeatPayment payment = paymentRepository.lockByOrderId(orderId)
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
            releaseCouponIfAny(payment);
            throw ApiException.badRequest("This payment link has expired. Ask admin to send a new link.");
        }

        String requestedCoupon = StringUtils.hasText(rawCouponCode)
                ? rawCouponCode.trim().toUpperCase(Locale.ROOT)
                : null;
        String currentCoupon = StringUtils.hasText(payment.getCouponCode())
                ? payment.getCouponCode().trim().toUpperCase(Locale.ROOT)
                : null;

        if (Objects.equals(requestedCoupon, currentCoupon)) {
            if (!StringUtils.hasText(payment.getPaymentSessionId())) {
                throw ApiException.badRequest("Payment session is missing. Ask admin to send a new link.");
            }
            return view(payment);
        }

        if (!cashfreeProperties.configured()) {
            throw ApiException.badRequest("Cashfree payment gateway is not configured");
        }
        User owner = requireOwner(payment.getOwnerUserId());
        String phone = digits(StringUtils.hasText(customerPhone) ? customerPhone : owner.getMobile());
        if (phone.length() != 10) {
            throw ApiException.badRequest("Add a valid 10-digit Indian mobile number on your account before paying");
        }

        BigDecimal baseAmount = payment.getBaseAmountInr() != null ? payment.getBaseAmountInr() : payment.getAmountInr();
        UUID idSource = payment.getRequestUuid() != null ? payment.getRequestUuid() : payment.getUuid();
        String newOrderId = ORDER_PREFIX
                + idSource.toString().replace("-", "").substring(0, 12)
                + "-"
                + Long.toString(System.currentTimeMillis(), 36);

        // Release any previously reserved coupon on this link before evaluating the requested coupon.
        releaseCouponIfAny(payment);

        BigDecimal discount = BigDecimal.ZERO;
        String appliedCode = null;
        BigDecimal finalPayable = baseAmount;
        if (requestedCoupon != null) {
            RewardDiscountQuote quote = rewardCouponService.quoteForUser(actorUserId, requestedCoupon, baseAmount, newOrderId);
            discount = quote.discountAmount();
            appliedCode = quote.code();
            finalPayable = baseAmount.subtract(discount).max(BigDecimal.ONE);
        }

        payment.setStatus(StoreSeatPayment.Status.CANCELLED);
        paymentRepository.save(payment);

        StoreSeatPayment discounted = paymentRepository.save(StoreSeatPayment.builder()
                .kind(payment.getKind() == null ? StoreSeatPayment.Kind.REQUEST : payment.getKind())
                .requestUuid(payment.getRequestUuid())
                .storeNumber(payment.getStoreNumber())
                .ownerUserId(payment.getOwnerUserId())
                .extraSeats(payment.getExtraSeats())
                .baseAmountInr(baseAmount)
                .amountInr(finalPayable)
                .couponCode(appliedCode)
                .discountAmount(discount)
                .orderId(newOrderId)
                .status(StoreSeatPayment.Status.CREATED)
                .expiresAt(payment.getExpiresAt())
                .mailDescription(payment.getMailDescription())
                .recipientEmails(payment.getRecipientEmails())
                .expiryHours(payment.getExpiryHours())
                .createdBy(payment.getCreatedBy())
                .build());

        if (appliedCode != null) {
            rewardCouponService.reserve(actorUserId, appliedCode, newOrderId);
        }

        String origin = properties.cors().publicAppOrigin();
        String returnUrl = origin + "/supplier/seat-pay?order_id={order_id}";
        String notifyUrl = origin + "/api/v1/payments/cashfree/webhook";
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("kind", "store-seat");
        notes.put("rid", idSource.toString().replace("-", "").substring(0, 16));
        notes.put("uid", String.valueOf(owner.getId()));
        if (appliedCode != null) {
            notes.put("coupon", appliedCode);
        }

        PaymentProvider.CheckoutSession session = paymentGatewayService.checkout(new PaymentCheckoutCommand(
                owner.getId(),
                "STORE_SEAT",
                finalPayable,
                "INR",
                StringUtils.hasText(owner.getName()) ? owner.getName().trim() : "Catalog Studio store",
                owner.getEmail(),
                phone,
                newOrderId,
                returnUrl,
                notifyUrl,
                notes
        ));
        String sessionId = null;
        if (StringUtils.hasText(session.checkoutUrl()) && session.checkoutUrl().startsWith("cashfree-session:")) {
            sessionId = session.checkoutUrl().substring("cashfree-session:".length());
        }
        discounted.setPaymentSessionId(sessionId);
        discounted.setCheckoutUrl(session.checkoutUrl());
        discounted.setStatus(StoreSeatPayment.Status.SENT);
        paymentRepository.save(discounted);

        if (discounted.getKind() == StoreSeatPayment.Kind.REQUEST && discounted.getRequestUuid() != null) {
            Long reviewerId = discounted.getCreatedBy() != null ? discounted.getCreatedBy() : actorUserId;
            supplierSeatClient.markPaymentSent(
                    discounted.getRequestUuid(), reviewerId, finalPayable, newOrderId, discounted.getExpiresAt());
        }
        return view(discounted);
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
        if (StringUtils.hasText(payment.getCouponCode())) {
            BigDecimal base = payment.getBaseAmountInr() != null ? payment.getBaseAmountInr() : payment.getAmountInr();
            rewardCouponService.redeemAtomically(
                    payment.getOwnerUserId(),
                    payment.getCouponCode(),
                    base,
                    "STORE_SEAT",
                    orderId);
        }
        if (payment.getKind() == StoreSeatPayment.Kind.ADDON || payment.getRequestUuid() == null) {
            // Historical self-serve packs already collected money. Keep granting those paid add-ons.
            supplierSeatClient.grantAddon(payment.getOwnerUserId(), payment.getExtraSeats(), orderId);
        } else {
            supplierSeatClient.markPaid(payment.getRequestUuid(), orderId);
        }
        return true;
    }

    @Transactional
    public Map<String, Object> applySeats(UUID requestId, Long adminUserId) {
        SeatRequestSnapshot request = supplierSeatClient.getRequest(requestId);
        if ("FULFILLED".equals(request.status())) {
            return Map.of("status", "FULFILLED", "storeNumber", request.storeNumber(), "extraSeats", request.extraSeats());
        }
        StoreSeatPayment paid = null;
        for (StoreSeatPayment payment : paymentRepository.findByRequestUuidOrderByCreatedAtDesc(requestId)) {
            expireIfNeeded(payment);
            if (payment.getStatus() != StoreSeatPayment.Status.PAID && StringUtils.hasText(payment.getOrderId())) {
                refreshStatus(payment.getOrderId(), adminUserId, true);
                payment = paymentRepository.findByOrderId(payment.getOrderId()).orElse(payment);
            }
            if (payment.getStatus() == StoreSeatPayment.Status.PAID) {
                paid = payment;
                break;
            }
        }
        if (paid == null) {
            throw ApiException.badRequest("Payment is not confirmed yet. Wait for Cashfree, then apply seats.");
        }
        supplierSeatClient.markPaid(requestId, paid.getOrderId());
        SeatRequestSnapshot fulfilled = supplierSeatClient.fulfill(requestId, paid.getOrderId());
        User owner = requireOwner(request.ownerUserId());
        StoreQuotaSnapshot quota = supplierSeatClient.findOwnerQuota(owner.getId()).orElse(null);
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", owner.getName() == null ? "there" : owner.getName());
        vars.put("storeNumber", String.valueOf(request.storeNumber()));
        vars.put("storeName", request.storeName() == null ? "" : request.storeName());
        vars.put("extraSeats", String.valueOf(request.extraSeats()));
        vars.put("staffSeatLimit", quota == null ? "" : String.valueOf(quota.staffSeatLimit()));
        templatedEmailService.send("store-seat-granted", owner.getEmail(), vars);
        if (StringUtils.hasText(request.storeEmail()) && !request.storeEmail().equalsIgnoreCase(owner.getEmail())) {
            templatedEmailService.send("store-seat-granted", request.storeEmail(), vars);
        }
        audit(adminUserId, "STORE_SEAT_LIMIT_APPLIED", requestId.toString(), Map.of(
                "storeNumber", request.storeNumber(),
                "extraSeats", request.extraSeats(),
                "orderId", paid.getOrderId(),
                "staffSeatLimit", quota == null ? 0 : quota.staffSeatLimit()
        ));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", fulfilled.status());
        out.put("storeNumber", fulfilled.storeNumber());
        out.put("extraSeats", fulfilled.extraSeats());
        out.put("staffSeatLimit", quota == null ? null : quota.staffSeatLimit());
        out.put("orderId", paid.getOrderId());
        return out;
    }

    @Transactional
    public Map<String, Object> rejectRequest(UUID requestId, Long adminUserId, String adminNote) {
        for (StoreSeatPayment existing : paymentRepository.findByRequestUuidOrderByCreatedAtDesc(requestId)) {
            if (existing.getStatus() == StoreSeatPayment.Status.CREATED
                    || existing.getStatus() == StoreSeatPayment.Status.SENT) {
                existing.setStatus(StoreSeatPayment.Status.CANCELLED);
                paymentRepository.save(existing);
                releaseCouponIfAny(existing);
            }
        }
        SeatRequestSnapshot rejected = supplierSeatClient.reject(requestId, adminUserId, adminNote);
        audit(adminUserId, "STORE_SEAT_REQUEST_REJECTED", requestId.toString(), Map.of(
                "storeNumber", rejected.storeNumber()
        ));
        return Map.of("status", rejected.status(), "storeNumber", rejected.storeNumber());
    }

    @Transactional
    public int expireDuePayments() {
        Instant now = Instant.now();
        int expired = 0;
        for (StoreSeatPayment payment : paymentRepository.findByStatusInAndExpiresAtBefore(
                List.of(StoreSeatPayment.Status.CREATED, StoreSeatPayment.Status.SENT), now)) {
            payment.setStatus(StoreSeatPayment.Status.EXPIRED);
            paymentRepository.save(payment);
            releaseCouponIfAny(payment);
            expired++;
        }
        return expired;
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

    private List<String> resolveRecipients(User owner, SeatRequestSnapshot request, SeatPaymentLinkRequest body) {
        boolean sendOwner = body.sendToOwnerEmail() == null || Boolean.TRUE.equals(body.sendToOwnerEmail());
        boolean sendStore = body.sendToStoreEmail() == null || Boolean.TRUE.equals(body.sendToStoreEmail());
        Set<String> recipients = new LinkedHashSet<>();
        if (sendOwner && StringUtils.hasText(owner.getEmail())) {
            recipients.add(owner.getEmail().trim().toLowerCase(Locale.ROOT));
        }
        if (sendStore && StringUtils.hasText(request.storeEmail())) {
            recipients.add(request.storeEmail().trim().toLowerCase(Locale.ROOT));
        }
        List<String> extra = body.extraEmails() == null ? List.of() : body.extraEmails();
        if (extra.size() > MAX_EXTRA_EMAILS) {
            throw ApiException.badRequest("Add at most 5 extra email addresses");
        }
        for (String raw : extra) {
            if (!StringUtils.hasText(raw)) {
                continue;
            }
            String email = raw.trim().toLowerCase(Locale.ROOT);
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                throw ApiException.badRequest("Enter a valid extra email address: " + raw.trim());
            }
            recipients.add(email);
        }
        if (recipients.isEmpty()) {
            throw ApiException.badRequest("Select at least one recipient email");
        }
        return new ArrayList<>(recipients);
    }

    private void audit(Long adminUserId, String action, String entityId, Map<String, Object> metadata) {
        if (adminUserId == null) {
            return;
        }
        userRepository.findById(adminUserId).ifPresent(admin ->
                auditService.log(admin, action, "STORE_SEAT_REQUEST", entityId, null, metadata));
    }

    private static String plainText(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String text = raw.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
        return text.length() > 2000 ? text.substring(0, 2000) : text;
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
            releaseCouponIfAny(payment);
        }
    }

    private void releaseCouponIfAny(StoreSeatPayment payment) {
        if (payment != null && StringUtils.hasText(payment.getCouponCode())) {
            rewardCouponService.release(payment.getCouponCode(), payment.getOrderId());
        }
    }

    private Map<String, Object> checkoutView(StoreSeatPayment payment) {
        Map<String, Object> out = view(payment);
        out.put("payLink", properties.cors().publicAppOrigin() + "/subscription?addon_order=" + payment.getOrderId());
        return out;
    }

    private Map<String, Object> view(StoreSeatPayment payment) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", payment.getOrderId());
        out.put("kind", payment.getKind() == null ? StoreSeatPayment.Kind.REQUEST.name() : payment.getKind().name());
        out.put("storeNumber", payment.getStoreNumber());
        out.put("extraSeats", payment.getExtraSeats());
        out.put("baseAmountInr", payment.getBaseAmountInr() != null ? payment.getBaseAmountInr() : payment.getAmountInr());
        out.put("amountInr", payment.getAmountInr());
        out.put("couponCode", payment.getCouponCode());
        out.put("discountAmount", payment.getDiscountAmount() == null ? BigDecimal.ZERO : payment.getDiscountAmount());
        out.put("status", payment.getStatus().name());
        out.put("expiresAt", payment.getExpiresAt());
        out.put("paymentSessionId", payment.getPaymentSessionId());
        out.put("cashfreeMode", cashfreeProperties.production() ? "production" : "sandbox");
        out.put("paidAt", payment.getPaidAt());
        out.put("gatewayPaymentId", payment.getGatewayPaymentId());
        out.put("mailDescription", payment.getMailDescription());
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
