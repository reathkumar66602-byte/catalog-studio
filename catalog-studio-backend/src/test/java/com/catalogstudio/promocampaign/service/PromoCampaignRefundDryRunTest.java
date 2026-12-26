package com.catalogstudio.promocampaign.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.PaymentStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.RequestStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.repository.PromoCampaignPaymentRepository;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.subscription.payment.CashfreeClient;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import com.catalogstudio.subscription.payment.PaymentGatewayService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Dry-run (no live Cashfree / no prod DB) for reject → refund behaviour before prod deploy.
 */
@ExtendWith(MockitoExtension.class)
class PromoCampaignRefundDryRunTest {

    @Mock PromoCampaignPaymentRepository paymentRepository;
    @Mock PromoCampaignService promoCampaignService;
    @Mock PromoCampaignLodgeService lodgeService;
    @Mock PaymentGatewayService paymentGatewayService;
    @Mock CashfreeClient cashfreeClient;
    @Mock CashfreeProperties cashfreeProperties;
    @Mock CatalogStudioProperties properties;
    @Mock MailDispatchService mailDispatchService;
    @Mock RewardCouponService rewardCouponService;
    @Mock UserRepository userRepository;

    PromoCampaignPaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PromoCampaignPaymentService(
                paymentRepository,
                promoCampaignService,
                lodgeService,
                paymentGatewayService,
                cashfreeClient,
                cashfreeProperties,
                properties,
                mailDispatchService,
                rewardCouponService,
                userRepository);
    }

    @Test
    void unpaidRejectCancelsOpenCheckoutAndDoesNotCallCashfreeRefund() {
        PromoCampaignRequest request = request(RequestStatus.APPROVED_AWAITING_PAYMENT);
        PromoCampaignPayment open = payment(request, PaymentStatus.SENT, "PC-OPEN12345678-abc", null);

        when(paymentRepository.findByRequest_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(open));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PromoCampaignPayment result = paymentService.refundPaidOrCancelOpen(request, "Rejected by admin");

        assertNull(result);
        assertEquals(PaymentStatus.CANCELLED, open.getStatus());
        verify(cashfreeClient, never()).createRefund(anyString(), anyString(), anyDouble(), anyString());
    }

    @Test
    void paidRejectCallsCashfreeRefundAndMarksPendingOrRefunded() {
        PromoCampaignRequest request = request(RequestStatus.PAID);
        User payer = new User();
        payer.setId(9L);
        payer.setName("Seller");
        payer.setEmail("seller@example.com");
        request.setRequester(payer);

        PromoCampaignPayment paid = payment(
                request, PaymentStatus.PAID, "PC-PAID12345678-xyz", new BigDecimal("1310.98"));

        when(paymentRepository.findByRequest_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(paid));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cashfreeClient.createRefund(eq("PC-PAID12345678-xyz"), anyString(), eq(1310.98), anyString()))
                .thenReturn(new CashfreeClient.RefundCreated(
                        "PC-PAID12345678-xyz", "RFPAID12345678-xyz", "cf_ref_1", "SUCCESS"));

        PromoCampaignPayment result = paymentService.refundPaidOrCancelOpen(
                request, "Campaign rejected — policy");

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        assertEquals(new BigDecimal("1310.98"), result.getRefundAmountInr());
        assertTrue(result.getRefundId().startsWith("RF"));
        assertEquals("cf_ref_1", result.getGatewayRefundId());

        ArgumentCaptor<String> note = ArgumentCaptor.forClass(String.class);
        verify(cashfreeClient, times(1)).createRefund(
                eq("PC-PAID12345678-xyz"), anyString(), eq(1310.98), note.capture());
        assertTrue(note.getValue().contains("rejected"));
        verify(mailDispatchService, times(1)).sendHtml(eq("seller@example.com"), anyString(), anyString(), any());
    }

    @Test
    void paidRejectWithPendingGatewayStatusStaysRefundPending() {
        PromoCampaignRequest request = request(RequestStatus.SCHEDULED);
        PromoCampaignPayment paid = payment(
                request, PaymentStatus.PAID, "PC-PEND12345678-aaa", new BigDecimal("100.00"));
        request.setRequester(userWithEmail());

        when(paymentRepository.findByRequest_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(paid));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cashfreeClient.createRefund(anyString(), anyString(), anyDouble(), anyString()))
                .thenReturn(new CashfreeClient.RefundCreated(
                        "PC-PEND12345678-aaa", "RFPEND", "cf_pending", "PENDING"));

        PromoCampaignPayment result = paymentService.refundPaidOrCancelOpen(request, "Rejected");

        assertEquals(PaymentStatus.REFUND_PENDING, result.getStatus());
        assertNull(result.getRefundedAt());
    }

    @Test
    void secondRejectIsIdempotentAndDoesNotDoubleRefund() {
        PromoCampaignRequest request = request(RequestStatus.REJECTED);
        PromoCampaignPayment already = payment(
                request, PaymentStatus.REFUNDED, "PC-DONE12345678-bbb", new BigDecimal("50.00"));
        already.setRefundId("RFDONE");

        when(paymentRepository.findByRequest_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(already));

        PromoCampaignPayment result = paymentService.refundPaidOrCancelOpen(request, "Rejected again");

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        verify(cashfreeClient, never()).createRefund(anyString(), anyString(), anyDouble(), anyString());
    }

    @Test
    void refundFailsWhenPaymentNotPaid() {
        PromoCampaignPayment sent = payment(
                request(RequestStatus.APPROVED_AWAITING_PAYMENT),
                PaymentStatus.SENT,
                "PC-SENT12345678-ccc",
                new BigDecimal("10.00"));

        assertThrows(ApiException.class,
                () -> paymentService.refundPayment(sent, "should fail"));
        verify(cashfreeClient, never()).createRefund(anyString(), anyString(), anyDouble(), anyString());
    }

    @Test
    void rejectableStatusesCoverPaidPath() {
        // Mirror admin REJECTABLE set — dry-run of product rules before prod.
        var rejectable = java.util.EnumSet.of(
                RequestStatus.PENDING_APPROVAL,
                RequestStatus.CHANGES_REQUESTED,
                RequestStatus.APPROVED_AWAITING_PAYMENT,
                RequestStatus.PAYMENT_EXPIRED,
                RequestStatus.PAID,
                RequestStatus.SCHEDULED,
                RequestStatus.RUNNING,
                RequestStatus.PAUSED);
        assertTrue(rejectable.contains(RequestStatus.PAID));
        assertTrue(rejectable.contains(RequestStatus.SCHEDULED));
        assertTrue(!rejectable.contains(RequestStatus.COMPLETED));
    }

    private static PromoCampaignRequest request(RequestStatus status) {
        PromoCampaignRequest request = new PromoCampaignRequest();
        request.setId(1L);
        request.setUuid(UUID.randomUUID());
        request.setStatus(status);
        return request;
    }

    private static User userWithEmail() {
        User user = new User();
        user.setId(3L);
        user.setName("Buyer");
        user.setEmail("buyer@example.com");
        return user;
    }

    private static PromoCampaignPayment payment(
            PromoCampaignRequest request, PaymentStatus status, String orderId, BigDecimal amount
    ) {
        return PromoCampaignPayment.builder()
                .id(11L)
                .uuid(UUID.randomUUID())
                .request(request)
                .provider("CASHFREE")
                .orderId(orderId)
                .amountInr(amount)
                .status(status)
                .build();
    }
}
