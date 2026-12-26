package com.catalogstudio.storeseats.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.audit.service.AuditService;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.referral.service.RewardCouponService;
import com.catalogstudio.referral.service.RewardCouponService.RewardDiscountQuote;
import com.catalogstudio.storeseats.client.SupplierSeatClient;
import com.catalogstudio.storeseats.entity.StoreSeatPayment;
import com.catalogstudio.storeseats.repository.StoreSeatPaymentRepository;
import com.catalogstudio.subscription.payment.CashfreeClient;
import com.catalogstudio.subscription.payment.CashfreeProperties;
import com.catalogstudio.subscription.payment.PaymentCheckoutCommand;
import com.catalogstudio.subscription.payment.PaymentGatewayService;
import com.catalogstudio.subscription.payment.PaymentProvider;
import com.catalogstudio.subscription.service.BillingSettingsService;
import com.catalogstudio.subscription.service.PricingService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StoreSeatPaymentCouponTest {

    private SupplierSeatClient supplierSeatClient;
    private StoreSeatPaymentRepository paymentRepository;
    private UserRepository userRepository;
    private PaymentGatewayService paymentGatewayService;
    private CashfreeClient cashfreeClient;
    private CashfreeProperties cashfreeProperties;
    private CatalogStudioProperties properties;
    private TemplatedEmailService templatedEmailService;
    private BillingSettingsService billingSettingsService;
    private PricingService pricingService;
    private RewardCouponService rewardCouponService;
    private AuditService auditService;

    private StoreSeatPaymentService service;

    @BeforeEach
    void setUp() {
        supplierSeatClient = mock(SupplierSeatClient.class);
        paymentRepository = mock(StoreSeatPaymentRepository.class);
        userRepository = mock(UserRepository.class);
        paymentGatewayService = mock(PaymentGatewayService.class);
        cashfreeClient = mock(CashfreeClient.class);
        cashfreeProperties = mock(CashfreeProperties.class);
        properties = mock(CatalogStudioProperties.class);
        templatedEmailService = mock(TemplatedEmailService.class);
        billingSettingsService = mock(BillingSettingsService.class);
        pricingService = mock(PricingService.class);
        rewardCouponService = mock(RewardCouponService.class);
        auditService = mock(AuditService.class);

        when(cashfreeProperties.configured()).thenReturn(true);
        when(cashfreeProperties.production()).thenReturn(false);
        var cors = mock(CatalogStudioProperties.Cors.class);
        when(cors.publicAppOrigin()).thenReturn("https://www.catalogstudio.in");
        when(properties.cors()).thenReturn(cors);

        service = new StoreSeatPaymentService(
                supplierSeatClient,
                paymentRepository,
                userRepository,
                paymentGatewayService,
                cashfreeClient,
                cashfreeProperties,
                properties,
                templatedEmailService,
                billingSettingsService,
                pricingService,
                rewardCouponService,
                auditService
        );
    }

    @Test
    void checkoutWithoutCouponReusesExistingSessionUnchanged() {
        StoreSeatPayment existing = StoreSeatPayment.builder()
                .id(1L)
                .uuid(UUID.randomUUID())
                .requestUuid(UUID.randomUUID())
                .kind(StoreSeatPayment.Kind.REQUEST)
                .storeNumber(101L)
                .ownerUserId(7L)
                .extraSeats(3)
                .baseAmountInr(new BigDecimal("500.00"))
                .amountInr(new BigDecimal("500.00"))
                .discountAmount(BigDecimal.ZERO)
                .orderId("SS-ORIG12345678-1")
                .paymentSessionId("session_orig")
                .status(StoreSeatPayment.Status.SENT)
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();
        when(paymentRepository.lockByOrderId("SS-ORIG12345678-1")).thenReturn(Optional.of(existing));

        Map<String, Object> result = service.startCheckout("SS-ORIG12345678-1", 7L, null, null);

        assertThat(result.get("orderId")).isEqualTo("SS-ORIG12345678-1");
        assertThat(result.get("paymentSessionId")).isEqualTo("session_orig");
        assertThat((BigDecimal) result.get("amountInr")).isEqualByComparingTo("500.00");
        verify(paymentGatewayService, never()).checkout(any());
        verify(rewardCouponService, never()).reserve(any(), any(), any());
    }

    @Test
    void checkoutWithFiftyPercentReferralCouponCreatesDiscountedSessionAndRedeemsOnPaidWebhook() {
        UUID reqId = UUID.randomUUID();
        StoreSeatPayment original = StoreSeatPayment.builder()
                .id(1L)
                .uuid(UUID.randomUUID())
                .requestUuid(reqId)
                .kind(StoreSeatPayment.Kind.REQUEST)
                .storeNumber(101L)
                .ownerUserId(7L)
                .extraSeats(3)
                .baseAmountInr(new BigDecimal("500.00"))
                .amountInr(new BigDecimal("500.00"))
                .discountAmount(BigDecimal.ZERO)
                .orderId("SS-ORIG12345678-1")
                .paymentSessionId("session_orig")
                .status(StoreSeatPayment.Status.SENT)
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .createdBy(1L)
                .build();
        User owner = User.builder()
                .id(7L)
                .uuid(UUID.randomUUID())
                .name("Store Owner")
                .email("owner@store.in")
                .mobile("9876543210")
                .build();

        when(paymentRepository.lockByOrderId("SS-ORIG12345678-1")).thenReturn(Optional.of(original));
        when(userRepository.findById(7L)).thenReturn(Optional.of(owner));
        when(rewardCouponService.quoteForUser(eq(7L), eq("RW-HALF5000"), eq(new BigDecimal("500.00")), any()))
                .thenReturn(new RewardDiscountQuote(
                        "RW-HALF5000", "PERCENT", new BigDecimal("50.00"),
                        new BigDecimal("250.00"), "50% off (referral reward)"));
        when(paymentRepository.save(any(StoreSeatPayment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentGatewayService.checkout(any(PaymentCheckoutCommand.class))).thenAnswer(inv -> {
            PaymentCheckoutCommand cmd = inv.getArgument(0);
            return new PaymentProvider.CheckoutSession("CASHFREE", "cashfree-session:sess_disc", cmd.linkId(), cmd.linkId());
        });

        Map<String, Object> result = service.startCheckout("SS-ORIG12345678-1", 7L, null, "RW-HALF5000");

        assertThat(original.getStatus()).isEqualTo(StoreSeatPayment.Status.CANCELLED);
        assertThat((BigDecimal) result.get("baseAmountInr")).isEqualByComparingTo("500.00");
        assertThat((BigDecimal) result.get("discountAmount")).isEqualByComparingTo("250.00");
        assertThat((BigDecimal) result.get("amountInr")).isEqualByComparingTo("250.00");
        assertThat(result.get("couponCode")).isEqualTo("RW-HALF5000");
        assertThat(result.get("paymentSessionId")).isEqualTo("sess_disc");

        ArgumentCaptor<PaymentCheckoutCommand> cmdCaptor = ArgumentCaptor.forClass(PaymentCheckoutCommand.class);
        verify(paymentGatewayService).checkout(cmdCaptor.capture());
        assertThat(cmdCaptor.getValue().amount()).isEqualByComparingTo("250.00");
        String newOrderId = cmdCaptor.getValue().linkId();
        verify(rewardCouponService).reserve(7L, "RW-HALF5000", newOrderId);
        verify(supplierSeatClient).markPaymentSent(eq(reqId), eq(1L), eq(new BigDecimal("250.00")), eq(newOrderId), any());

        // Paid webhook redeems coupon atomically under STORE_SEAT
        StoreSeatPayment discounted = StoreSeatPayment.builder()
                .id(2L)
                .uuid(UUID.randomUUID())
                .requestUuid(reqId)
                .kind(StoreSeatPayment.Kind.REQUEST)
                .storeNumber(101L)
                .ownerUserId(7L)
                .extraSeats(3)
                .baseAmountInr(new BigDecimal("500.00"))
                .amountInr(new BigDecimal("250.00"))
                .couponCode("RW-HALF5000")
                .discountAmount(new BigDecimal("250.00"))
                .orderId(newOrderId)
                .status(StoreSeatPayment.Status.SENT)
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();
        when(paymentRepository.lockByOrderId(newOrderId)).thenReturn(Optional.of(discounted));

        boolean handled = service.claimPaidWebhook(newOrderId, "cf_pay_99");
        assertThat(handled).isTrue();
        assertThat(discounted.getStatus()).isEqualTo(StoreSeatPayment.Status.PAID);
        verify(rewardCouponService).redeemAtomically(
                7L, "RW-HALF5000", new BigDecimal("500.00"), "STORE_SEAT", newOrderId);
        verify(supplierSeatClient).markPaid(reqId, newOrderId);
    }
}
