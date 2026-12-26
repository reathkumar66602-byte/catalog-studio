package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.PaymentStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.repository.PromoCampaignPaymentRepository;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import com.catalogstudio.subscription.payment.CashfreeClient;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import com.catalogstudio.subscription.payment.PaymentCheckoutCommand;
import com.catalogstudio.subscription.payment.PaymentGatewayService;
import com.catalogstudio.subscription.payment.PaymentProvider;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class PromoCampaignPaymentService {

    public static final String ORDER_PREFIX = "PC-";
    private static final long EXPIRE_HOURS = 48;

    private final PromoCampaignPaymentRepository paymentRepository;
    private final PromoCampaignService promoCampaignService;
    private final PromoCampaignLodgeService lodgeService;
    private final PaymentGatewayService paymentGatewayService;
    private final CashfreeClient cashfreeClient;
    private final CashfreeProperties cashfreeProperties;
    private final CatalogStudioProperties properties;
    private final MailDispatchService mailDispatchService;
    private final RewardCouponService rewardCouponService;
    private final UserRepository userRepository;

    @Transactional
    public PromoCampaignPayment createCheckout(PromoCampaignRequest request, User actor) {
        return createCheckout(request, actor, null, null);
    }

    @Transactional
    public PromoCampaignPayment createCheckout(PromoCampaignRequest request, User actor, String couponCode) {
        return createCheckout(request, actor, couponCode, null);
    }

    /**
     * Creates Cashfree checkout for an approved promotion.
     * {@code customerPhone} is optional when the payer already has a valid profile mobile
     * (same pattern as subscription checkout).
     */
    @Transactional
    public PromoCampaignPayment createCheckout(
            PromoCampaignRequest request, User actor, String couponCode, String customerPhone
    ) {
        if (request.getPayableInr() == null || request.getPayableInr().signum() <= 0) {
            throw ApiException.badRequest("Quoted payable amount is missing");
        }
        if (!cashfreeProperties.configured()) {
            throw ApiException.badRequest("Cashfree payment gateway is not configured");
        }
        if (request.getStatus() != RequestStatus.APPROVED_AWAITING_PAYMENT
                && request.getStatus() != RequestStatus.PAYMENT_EXPIRED) {
            throw ApiException.badRequest("Promotion is not awaiting payment");
        }
        User payer = request.getRequester();
        String phone = resolvePhone(payer, customerPhone);
        // Keep profile in sync when seller enters a number at checkout (for WhatsApp/SMS later).
        if (StringUtils.hasText(customerPhone) && !phone.equals(normalizeDigits(payer.getMobile()))) {
            payer.setMobile(phone);
            userRepository.save(payer);
        }
        if (request.getStatus() == RequestStatus.PAYMENT_EXPIRED) {
            promoCampaignService.transition(
                    request, RequestStatus.APPROVED_AWAITING_PAYMENT, actor, "Checkout restarted after expiry");
        }
        String orderId = ORDER_PREFIX
                + request.getUuid().toString().replace("-", "").substring(0, 12)
                + "-"
                + Long.toString(System.currentTimeMillis(), 36);

        // Cancel previous open payments and release any reserved reward coupons
        for (PromoCampaignPayment existing : paymentRepository.findByRequest_IdOrderByCreatedAtDesc(request.getId())) {
            if (existing.getStatus() == PaymentStatus.CREATED || existing.getStatus() == PaymentStatus.SENT) {
                existing.setStatus(PaymentStatus.CANCELLED);
                paymentRepository.save(existing);
                if (StringUtils.hasText(existing.getCouponCode())) {
                    rewardCouponService.release(existing.getCouponCode(), existing.getOrderId());
                }
            }
        }

        BigDecimal basePayable = request.getPayableInr();
        BigDecimal discount = BigDecimal.ZERO;
        String appliedCode = null;
        if (StringUtils.hasText(couponCode)) {
            RewardDiscountQuote quote = rewardCouponService.quoteForUser(payer.getId(), couponCode, basePayable, orderId);
            discount = quote.discountAmount();
            appliedCode = quote.code();
            rewardCouponService.reserve(payer.getId(), appliedCode, orderId);
        }
        BigDecimal finalPayable = basePayable.subtract(discount).max(BigDecimal.ONE);

        Instant expiresAt = Instant.now().plus(EXPIRE_HOURS, ChronoUnit.HOURS);
        PromoCampaignPayment payment = paymentRepository.save(PromoCampaignPayment.builder()
                .request(request)
                .provider("CASHFREE")
                .orderId(orderId)
                .amountInr(finalPayable)
                .couponCode(appliedCode)
                .discountAmount(discount)
                .status(PaymentStatus.CREATED)
                .expiresAt(expiresAt)
                .build());

        String origin = properties.cors().publicAppOrigin();
        String returnUrl = origin + "/promo-campaigns/payment-result?order_id={order_id}";
        String notifyUrl = origin + "/api/v1/payments/cashfree/webhook";

        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("kind", "promo");
        notes.put("rid", request.getUuid().toString().replace("-", "").substring(0, 16));
        notes.put("uid", String.valueOf(payer.getId()));
        if (appliedCode != null) {
            notes.put("coupon", appliedCode);
        }

        PaymentProvider.CheckoutSession session = paymentGatewayService.checkout(new PaymentCheckoutCommand(
                payer.getId(),
                "PROMO",
                finalPayable,
                "INR",
                StringUtils.hasText(payer.getName()) ? payer.getName().trim() : "Catalog Studio seller",
                payer.getEmail(),
                phone,
                orderId,
                returnUrl,
                notifyUrl,
                notes
        ));

        String paymentSessionId = null;
        if (StringUtils.hasText(session.checkoutUrl()) && session.checkoutUrl().startsWith("cashfree-session:")) {
            paymentSessionId = session.checkoutUrl().substring("cashfree-session:".length());
        }
        payment.setPaymentSessionId(paymentSessionId);
        payment.setStatus(PaymentStatus.SENT);
        paymentRepository.save(payment);

        notifyPayer(request, payment, paymentSessionId);
        log.info("Promo campaign Cashfree order created request={} orderId={} actor={}",
                request.getUuid(), orderId, actor == null ? "-" : actor.getId());
        return payment;
    }

    /**
     * Claim Cashfree paid webhook for PC-* order ids. Returns true when handled.
     */
    @Transactional
    public boolean claimPaidWebhook(String orderId, String gatewayPaymentId) {
        if (!StringUtils.hasText(orderId) || !orderId.startsWith(ORDER_PREFIX)) {
            return false;
        }
        PromoCampaignPayment payment = paymentRepository.findByOrderId(orderId).orElse(null);
        if (payment == null) {
            log.warn("Promo Cashfree paid webhook: no payment for orderId={}", orderId);
            return true; // claimed prefix; do not fall through to subscription
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            log.info("Promo payment already PAID orderId={}", orderId);
            return true;
        }
        PromoCampaignRequest request = payment.getRequest();
        Instant now = Instant.now();
        payment.setStatus(PaymentStatus.PAID);
        payment.setPaidAt(now);
        payment.setGatewayPaymentId(gatewayPaymentId);
        paymentRepository.save(payment);

        if (StringUtils.hasText(payment.getCouponCode()) && request.getRequester() != null) {
            rewardCouponService.redeemAtomically(
                    request.getRequester().getId(),
                    payment.getCouponCode(),
                    request.getPayableInr(),
                    "PROMO_CAMPAIGN",
                    orderId);
        }

        request.setPaidAt(now);
        promoCampaignService.transition(request, RequestStatus.PAID, null, "Cashfree payment confirmed · " + orderId);
        lodgeService.lodgeAfterPaid(request);
        return true;
    }

    public static boolean isPromoOrder(String orderId) {
        return StringUtils.hasText(orderId) && orderId.startsWith(ORDER_PREFIX);
    }

    /** Email after admin approval — seller will enter mobile and pay in the app. */
    public void notifyApprovedAwaitingPayment(PromoCampaignRequest request) {
        User payer = request.getRequester();
        if (payer == null || !StringUtils.hasText(payer.getEmail())) {
            return;
        }
        String subject = "Pay for your Catalog Studio promotion";
        String amount = request.getPayableInr() == null ? "-" : request.getPayableInr().toPlainString();
        String html = """
                <p>Hi %s,</p>
                <p>Your promotion was approved. Payable amount: <strong>₹%s</strong>.</p>
                <p>Open Catalog Studio → Promotions, enter your mobile if asked, and complete payment with Cashfree.</p>
                <p>Payment must be completed within 48 hours of starting checkout.</p>
                """.formatted(escape(payer.getName()), amount);
        try {
            mailDispatchService.sendHtml(payer.getEmail(), subject, html, null);
        } catch (Exception ex) {
            log.warn("Failed to email promo approval notice to {}: {}", payer.getEmail(), ex.toString());
        }
    }

    private void notifyPayer(PromoCampaignRequest request, PromoCampaignPayment payment, String sessionId) {
        User payer = request.getRequester();
        if (payer == null || !StringUtils.hasText(payer.getEmail())) {
            return;
        }
        String subject = "Complete Cashfree payment for your Catalog Studio promotion";
        String html = """
                <p>Hi %s,</p>
                <p>Your promotion checkout is ready. Payable amount: <strong>₹%s</strong>.</p>
                <p>Open Catalog Studio → Promotions and finish payment (order <code>%s</code>).</p>
                <p>This payment session expires in 48 hours.</p>
                """.formatted(
                escape(payer.getName()),
                payment.getAmountInr().toPlainString(),
                payment.getOrderId()
        );
        try {
            mailDispatchService.sendHtml(payer.getEmail(), subject, html, null);
        } catch (Exception ex) {
            log.warn("Failed to email promo payment notice to {}: {}", payer.getEmail(), ex.toString());
        }
        if (!StringUtils.hasText(sessionId)) {
            log.warn("Promo payment missing session id for order {}", payment.getOrderId());
        }
    }

    /**
     * Cancels unpaid checkouts and refunds any PAID Cashfree order back to the payer's source account.
     * Idempotent when already REFUNDED / REFUND_PENDING with the same refund_id.
     */
    @Transactional
    public PromoCampaignPayment refundPaidOrCancelOpen(PromoCampaignRequest request, String reason) {
        PromoCampaignPayment paid = null;
        for (PromoCampaignPayment existing : paymentRepository.findByRequest_IdOrderByCreatedAtDesc(request.getId())) {
            if (existing.getStatus() == PaymentStatus.CREATED || existing.getStatus() == PaymentStatus.SENT) {
                existing.setStatus(PaymentStatus.CANCELLED);
                paymentRepository.save(existing);
                if (StringUtils.hasText(existing.getCouponCode())) {
                    rewardCouponService.release(existing.getCouponCode(), existing.getOrderId());
                }
                continue;
            }
            if (existing.getStatus() == PaymentStatus.REFUNDED || existing.getStatus() == PaymentStatus.REFUND_PENDING) {
                return existing;
            }
            if (existing.getStatus() == PaymentStatus.PAID && paid == null) {
                paid = existing;
            }
        }
        if (paid == null) {
            return null;
        }
        return refundPayment(paid, reason);
    }

    @Transactional
    public PromoCampaignPayment refundPayment(PromoCampaignPayment payment, String reason) {
        if (payment.getStatus() == PaymentStatus.REFUNDED || payment.getStatus() == PaymentStatus.REFUND_PENDING) {
            return payment;
        }
        if (payment.getStatus() != PaymentStatus.PAID && payment.getStatus() != PaymentStatus.REFUND_FAILED) {
            throw ApiException.badRequest("Only paid promo payments can be refunded");
        }
        BigDecimal amount = payment.getAmountInr();
        if (amount == null || amount.signum() <= 0) {
            throw ApiException.badRequest("Payment amount missing for refund");
        }
        String refundId = payment.getRefundId();
        if (!StringUtils.hasText(refundId)) {
            refundId = "RF" + payment.getOrderId().replace(ORDER_PREFIX, "");
            if (refundId.length() > 40) {
                refundId = refundId.substring(0, 40);
            }
            payment.setRefundId(refundId);
        }
        String note = StringUtils.hasText(reason) ? reason.trim() : "Campaign rejected — auto refund";
        payment.setRefundNote(note);
        payment.setRefundAmountInr(amount);
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        paymentRepository.save(payment);

        CashfreeClient.RefundCreated created = cashfreeClient.createRefund(
                payment.getOrderId(),
                refundId,
                amount.doubleValue(),
                note);
        String gatewayStatus = created.status() == null ? "" : created.status().trim().toUpperCase(Locale.ROOT);
        payment.setGatewayRefundId(created.cfRefundId());
        payment.setRefundStatus(gatewayStatus.isBlank() ? "PENDING" : gatewayStatus);
        if (gatewayStatus.contains("SUCCESS") || gatewayStatus.equals("REFUNDED") || gatewayStatus.equals("COMPLETED")) {
            payment.setStatus(PaymentStatus.REFUNDED);
            payment.setRefundedAt(Instant.now());
        } else if (gatewayStatus.contains("FAIL") || gatewayStatus.contains("CANCEL")) {
            payment.setStatus(PaymentStatus.REFUND_FAILED);
        } else {
            // PENDING / ONHOLD — money is returning; treat as refund in progress.
            payment.setStatus(PaymentStatus.REFUND_PENDING);
        }
        paymentRepository.save(payment);
        notifyRefund(payment.getRequest(), payment);
        log.info("Promo campaign refund initiated request={} orderId={} refundId={} status={}",
                payment.getRequest().getUuid(), payment.getOrderId(), refundId, payment.getStatus());
        return payment;
    }

    private void notifyRefund(PromoCampaignRequest request, PromoCampaignPayment payment) {
        User payer = request.getRequester();
        if (payer == null || !StringUtils.hasText(payer.getEmail())) {
            return;
        }
        String subject = "Refund initiated for your Catalog Studio campaign";
        String html = """
                <p>Hi %s,</p>
                <p>Your promoted campaign was rejected/cancelled. A refund of <strong>₹%s</strong>
                has been initiated to your original payment method (order <code>%s</code>).</p>
                <p>Cashfree usually returns the amount in 5–7 working days depending on your bank.</p>
                """.formatted(
                escape(payer.getName()),
                payment.getRefundAmountInr() == null ? payment.getAmountInr().toPlainString()
                        : payment.getRefundAmountInr().toPlainString(),
                payment.getOrderId()
        );
        try {
            mailDispatchService.sendHtml(payer.getEmail(), subject, html, null);
        } catch (Exception ex) {
            log.warn("Failed to email promo refund notice to {}: {}", payer.getEmail(), ex.toString());
        }
    }

    private static String resolvePhone(User user, String override) {
        String raw = StringUtils.hasText(override) ? override : user.getMobile();
        String digits = normalizeDigits(raw);
        if (digits.length() != 10) {
            throw ApiException.badRequest(
                    "Add a valid 10-digit Indian mobile number before paying (enter it at checkout).");
        }
        return digits;
    }

    private static String normalizeDigits(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[^0-9]", "");
        if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        }
        return digits;
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
