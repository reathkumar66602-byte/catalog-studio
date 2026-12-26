package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.events.supplier.WholesaleOrderLifecycleEvent;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.supplier.messaging.DomainEventPublisher;
import com.catalogstudio.wholesale.dto.BuyerRefundBankOtpRequest;
import com.catalogstudio.wholesale.dto.DispatchOrderRequest;
import com.catalogstudio.wholesale.dto.OrderResponse;
import com.catalogstudio.wholesale.dto.OtpIssueResponse;
import com.catalogstudio.wholesale.dto.ProductCheckRequest;
import com.catalogstudio.wholesale.dto.RefundActionRequest;
import com.catalogstudio.wholesale.dto.ReturnRequestDto;
import com.catalogstudio.wholesale.dto.ReturnShipRequest;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleOrder.Status;
import com.catalogstudio.wholesale.entity.WholesaleOrderStatusHistory;
import com.catalogstudio.wholesale.entity.WholesaleOtpChallenge;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderStatusHistoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * Post-accept wholesale order lifecycle: payment, dispatch, return / exchange / cancel-after-dispatch,
 * product check, refund and exchange re-dispatch. Every status change appends a
 * {@link WholesaleOrderStatusHistory} row. Orders are always loaded through
 * {@link WholesaleOrderRepository#lockByUuid(UUID)} so concurrent transitions serialize.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WholesaleOrderLifecycleService {

    public static final String ROLE_BUYER = "BUYER";
    public static final String ROLE_SUPPLIER = "SUPPLIER";

    private static final long MAX_RECEIPT_BYTES = 5L * 1024 * 1024;

    private final WholesaleAccessService accessService;
    private final StoreWorkspaceService workspaceService;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleOrderRepository orderRepository;
    private final WholesaleOrderStatusHistoryRepository historyRepository;
    private final WholesaleOtpService otpService;
    private final UserDirectoryClient userDirectoryClient;
    private final StorageService storageService;
    private final WholesaleMapper mapper;
    private final DomainEventPublisher domainEventPublisher;
    private final StoreRecipientResolver storeRecipientResolver;

    // --- history helper -------------------------------------------------------------------

    /** Appends a status history row. Does not change the order. {@code from} may be null for the first entry. */
    @Transactional
    public void recordStatusChange(
            WholesaleOrder order, Status from, Status to, Long actorUserId, String actorRole, String note) {
        historyRepository.saveAndFlush(WholesaleOrderStatusHistory.builder()
                .orderId(order.getId())
                .fromStatus(from == null ? null : from.name())
                .toStatus(to.name())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .note(trimToNull(note))
                .build());
    }

    /** Moves the order to {@code to}, persists it, and appends history. */
    private void transition(WholesaleOrder order, Status to, Long actorUserId, String actorRole, String note) {
        Status from = order.getStatus();
        order.setStatus(to);
        orderRepository.saveAndFlush(order);
        recordStatusChange(order, from, to, actorUserId, actorRole, note);
    }

    // --- buyer ----------------------------------------------------------------------------

    @Transactional
    public OrderResponse submitPayment(
            Long buyerUserId,
            UUID orderId,
            String paymentConfirmationNote,
            boolean calledSupplierConfirmed,
            MultipartFile receipt
    ) {
        WholesaleOrder order = lockBuyerOrder(buyerUserId, orderId);
        requireStatus(order, "Payment can only be submitted for accepted orders", Status.ACCEPTED);
        if (!calledSupplierConfirmed) {
            throw ApiException.badRequest("Confirm you called the supplier before paying");
        }
        if (!StringUtils.hasText(paymentConfirmationNote)) {
            throw ApiException.badRequest("Add a payment confirmation note");
        }
        Instant now = Instant.now();
        String newKey = null;
        if (receipt != null && !receipt.isEmpty()) {
            StorageService.StoredFile stored = storeReceipt(receipt);
            newKey = stored.storageKey();
            deleteQuietly(order.getPaymentReceiptStorageKey());
            order.setPaymentReceiptUrl(stored.publicUrl());
            order.setPaymentReceiptStorageKey(stored.storageKey());
        }
        order.setPaymentConfirmationNote(paymentConfirmationNote.trim());
        order.setPaymentSubmittedAt(now);
        order.setPaidAt(now);
        try {
            transition(order, Status.PAYMENT_SUBMITTED, buyerUserId, ROLE_BUYER, paymentConfirmationNote);
            transition(order, Status.READY_FOR_DISPATCH, buyerUserId, ROLE_BUYER, "Payment submitted; ready for dispatch");
            emitOrderEvent(WholesaleOrderLifecycleEvent.PAYMENT_SUBMITTED, order, null);
        } catch (RuntimeException ex) {
            deleteQuietly(newKey);
            throw ex;
        }
        return mapper.orders(List.of(order), true).get(0);
    }

    @Transactional
    public OtpIssueResponse requestRefundBankOtp(Long buyerUserId, UUID orderId, BuyerRefundBankOtpRequest request) {
        accessService.requireLiveStockBuyer(buyerUserId);
        WholesaleOrder order = orderRepository.findByUuid(orderId)
                .filter(o -> Objects.equals(o.getBuyerUserId(), buyerUserId))
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        requireStatus(order, "Refund bank OTP can only be requested for dispatched orders",
                Status.DISPATCHED, Status.EXCHANGE_DISPATCHED);
        UserSnapshot user = userDirectoryClient.findById(buyerUserId)
                .orElseThrow(() -> ApiException.unauthorized("Please sign in again"));
        String payload = WholesaleOtpService.bankPayload(
                request.bankAccountName(),
                request.bankAccountNumber(),
                request.bankName(),
                request.bankIfsc(),
                request.bankBranch());
        WholesaleOtpService.IssuedOtp issued = otpService.issue(
                WholesaleOtpChallenge.Purpose.BUYER_REFUND_BANK,
                buyerUserId,
                user.email(),
                payload,
                order.getId(),
                order.getStoreId(),
                "Refund bank for order " + order.getOrderNumber());
        return new OtpIssueResponse(issued.challengeId(), issued.expiresAt(), issued.emailMasked());
    }

    @Transactional
    public OrderResponse requestReturn(Long buyerUserId, UUID orderId, ReturnRequestDto request) {
        WholesaleOrder order = lockBuyerOrder(buyerUserId, orderId);
        requireStatus(order, "Returns can only be requested for dispatched orders",
                Status.DISPATCHED, Status.EXCHANGE_DISPATCHED);
        if (request.otpChallengeId() == null || !StringUtils.hasText(request.otpCode())) {
            throw ApiException.badRequest("Verify the OTP sent to your email to confirm refund bank details");
        }
        String payload = WholesaleOtpService.bankPayload(
                request.bankAccountName(),
                request.bankAccountNumber(),
                request.bankName(),
                request.bankIfsc(),
                request.bankBranch());
        WholesaleOtpChallenge challenge = otpService.consume(
                request.otpChallengeId(),
                buyerUserId,
                WholesaleOtpChallenge.Purpose.BUYER_REFUND_BANK,
                request.otpCode(),
                payload);
        if (challenge.getOrderId() != null && !challenge.getOrderId().equals(order.getId())) {
            throw ApiException.badRequest("Invalid or expired OTP challenge");
        }

        Instant now = Instant.now();
        order.setReturnType(request.type().name());
        order.setReturnReason(request.reason().trim());
        order.setBuyerRefundBankAccountName(request.bankAccountName().trim());
        order.setBuyerRefundBankAccountNumber(request.bankAccountNumber().trim());
        order.setBuyerRefundBankName(request.bankName().trim());
        order.setBuyerRefundBankIfsc(request.bankIfsc().trim().toUpperCase(Locale.ROOT));
        order.setBuyerRefundBankBranch(trimToNull(request.bankBranch()));
        order.setBuyerRefundBankVerifiedAt(now);
        resetReturnCycle(order);

        Status target = request.type() == ReturnRequestDto.Type.EXCHANGE
                ? Status.EXCHANGE_REQUESTED
                : Status.RETURN_REQUESTED;
        transition(order, target, buyerUserId, ROLE_BUYER, request.type().name() + ": " + request.reason().trim());
        emitOrderEvent(
                target == Status.EXCHANGE_REQUESTED
                        ? WholesaleOrderLifecycleEvent.EXCHANGE_REQUESTED
                        : WholesaleOrderLifecycleEvent.RETURN_REQUESTED,
                order,
                request.reason().trim());
        return mapper.orders(List.of(order), true).get(0);
    }

    @Transactional
    public OrderResponse shipReturn(Long buyerUserId, UUID orderId, ReturnShipRequest request) {
        WholesaleOrder order = lockBuyerOrder(buyerUserId, orderId);
        requireStatus(order, "Return shipment can only be added after a return or exchange is requested",
                Status.RETURN_REQUESTED, Status.EXCHANGE_REQUESTED);
        order.setReturnCourierName(request.courierName().trim());
        order.setReturnTrackingNumber(request.trackingNumber().trim());
        order.setReturnTrackingUrl(trimToNull(request.trackingUrl()));
        order.setReturnShippedAt(Instant.now());
        Status target = order.getStatus() == Status.EXCHANGE_REQUESTED
                ? Status.EXCHANGE_IN_TRANSIT
                : Status.RETURN_IN_TRANSIT;
        transition(order, target, buyerUserId, ROLE_BUYER,
                request.courierName().trim() + " " + request.trackingNumber().trim());
        return mapper.orders(List.of(order), true).get(0);
    }

    // --- supplier -------------------------------------------------------------------------

    @Transactional
    public OrderResponse dispatch(Long supplierUserId, UUID orderId, DispatchOrderRequest request) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        // ACCEPTED is allowed for legacy orders that never went through payment submission.
        requireStatus(order, "Only orders ready for dispatch can be dispatched",
                Status.READY_FOR_DISPATCH, Status.ACCEPTED);
        if (order.getSource() == null || order.getSource() == WholesaleOrder.Source.ONLINE) {
            DeliveryAddress.requireCourierReady(order.getBuyerAddress());
        }
        order.setCourierName(request.courierName().trim());
        order.setCourierTrackingNumber(request.trackingNumber().trim());
        order.setCourierTrackingUrl(trimToNull(request.trackingUrl()));
        order.setDispatchedAt(Instant.now());
        String trackingDetail = request.courierName().trim() + " · " + request.trackingNumber().trim();
        transition(order, Status.DISPATCHED, supplierUserId, ROLE_SUPPLIER,
                request.courierName().trim() + " " + request.trackingNumber().trim());
        emitOrderEvent(WholesaleOrderLifecycleEvent.DISPATCHED, order, trackingDetail);
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse markReturnReceived(Long supplierUserId, UUID orderId) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "No returned parcel is in transit for this order",
                Status.RETURN_IN_TRANSIT, Status.EXCHANGE_IN_TRANSIT);
        boolean exchange = order.getStatus() == Status.EXCHANGE_IN_TRANSIT;
        order.setReturnReceivedAt(Instant.now());
        transition(order, exchange ? Status.EXCHANGE_RECEIVED : Status.RETURN_RECEIVED,
                supplierUserId, ROLE_SUPPLIER, "Returned parcel received");
        transition(order, exchange ? Status.EXCHANGE_CHECKING : Status.PRODUCT_CHECKING,
                supplierUserId, ROLE_SUPPLIER, "Product check started");
        emitOrderEvent(WholesaleOrderLifecycleEvent.RETURN_RECEIVED, order, exchange ? "Exchange parcel received" : "Return parcel received");
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse productCheck(Long supplierUserId, UUID orderId, ProductCheckRequest request) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "Product check is only available while a returned parcel is being checked",
                Status.PRODUCT_CHECKING, Status.EXCHANGE_CHECKING);
        boolean passed = request.result() == ProductCheckRequest.Result.PASSED;
        if (!passed && !StringUtils.hasText(request.note())) {
            throw ApiException.badRequest("Add a note explaining why the product check failed");
        }
        Status current = order.getStatus();
        order.setProductCheckResult(request.result().name());
        order.setProductCheckNote(trimToNull(request.note()));
        order.setProductCheckedAt(Instant.now());

        String note = "Product check " + request.result().name()
                + (StringUtils.hasText(request.note()) ? ": " + request.note().trim() : "");
        if (current == Status.EXCHANGE_CHECKING && passed) {
            transition(order, Status.EXCHANGE_ACCEPTED, supplierUserId, ROLE_SUPPLIER, note);
        } else {
            // RETURN/CANCEL path stays in PRODUCT_CHECKING (PASSED unlocks refund initiation);
            // a FAILED exchange stays in EXCHANGE_CHECKING. Either way the outcome is audited.
            orderRepository.saveAndFlush(order);
            recordStatusChange(order, current, current, supplierUserId, ROLE_SUPPLIER, note);
        }
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse initiateRefund(Long supplierUserId, UUID orderId, RefundActionRequest request) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "Refunds can only be initiated after the product check", Status.PRODUCT_CHECKING);
        if (!ProductCheckRequest.Result.PASSED.name().equals(order.getProductCheckResult())) {
            throw ApiException.conflict("The product check must pass before a refund can be initiated");
        }
        if (!StringUtils.hasText(order.getBuyerRefundBankAccountNumber())) {
            throw ApiException.conflict("The buyer has not provided refund bank details");
        }
        order.setRefundInitiatedAt(Instant.now());
        if (request != null && StringUtils.hasText(request.note())) {
            order.setRefundNote(request.note().trim());
        }
        transition(order, Status.REFUND_INITIATED, supplierUserId, ROLE_SUPPLIER, request == null ? null : request.note());
        emitOrderEvent(WholesaleOrderLifecycleEvent.REFUND_INITIATED, order, request == null ? null : trimToNull(request.note()));
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse markRefunded(Long supplierUserId, UUID orderId, RefundActionRequest request) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "Only orders with an initiated refund can be marked refunded", Status.REFUND_INITIATED);
        order.setRefundedAt(Instant.now());
        if (request != null && StringUtils.hasText(request.note())) {
            order.setRefundNote(request.note().trim());
        }
        transition(order, Status.REFUNDED, supplierUserId, ROLE_SUPPLIER, request == null ? null : request.note());
        emitOrderEvent(WholesaleOrderLifecycleEvent.REFUNDED, order, request == null ? null : trimToNull(request.note()));
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse markExchangeReadyToShip(Long supplierUserId, UUID orderId) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "Only accepted exchanges can be marked ready to ship", Status.EXCHANGE_ACCEPTED);
        transition(order, Status.EXCHANGE_READY_TO_SHIP, supplierUserId, ROLE_SUPPLIER, null);
        return mapper.orders(List.of(order), false).get(0);
    }

    @Transactional
    public OrderResponse dispatchExchange(Long supplierUserId, UUID orderId, DispatchOrderRequest request) {
        WholesaleOrder order = lockSupplierOrder(supplierUserId, orderId);
        requireStatus(order, "Only exchanges ready to ship can be dispatched", Status.EXCHANGE_READY_TO_SHIP);
        order.setExchangeCourierName(request.courierName().trim());
        order.setExchangeTrackingNumber(request.trackingNumber().trim());
        order.setExchangeTrackingUrl(trimToNull(request.trackingUrl()));
        order.setExchangeDispatchedAt(Instant.now());
        String detail = request.courierName().trim() + " · " + request.trackingNumber().trim();
        transition(order, Status.EXCHANGE_DISPATCHED, supplierUserId, ROLE_SUPPLIER,
                request.courierName().trim() + " " + request.trackingNumber().trim());
        emitOrderEvent(WholesaleOrderLifecycleEvent.EXCHANGE_DISPATCHED, order, detail);
        return mapper.orders(List.of(order), false).get(0);
    }

    private void emitOrderEvent(String type, WholesaleOrder order, String detail) {
        try {
            WholesaleStore store = storeRepository.findById(order.getStoreId()).orElse(null);
            domainEventPublisher.orderLifecycle(new WholesaleOrderLifecycleEvent(
                    type,
                    order.getUuid(),
                    order.getOrderNumber(),
                    store == null ? null : store.getOwnerUserId(),
                    order.getBuyerUserId(),
                    order.getBuyerEmail(),
                    order.getBuyerName(),
                    store == null ? null : store.getStoreName(),
                    order.getStatus() == null ? null : order.getStatus().name(),
                    order.getGrandTotal(),
                    order.getBillPdfUrl(),
                    Instant.now(),
                    detail,
                    storeRecipientResolver.resolveForStore(store)));
        } catch (RuntimeException ex) {
            log.warn("Could not publish order lifecycle event {} for {}: {}", type, order.getOrderNumber(), ex.toString());
        }
    }

    // --- internals ------------------------------------------------------------------------

    private WholesaleOrder lockBuyerOrder(Long buyerUserId, UUID orderId) {
        accessService.requireLiveStockBuyer(buyerUserId);
        WholesaleOrder order = orderRepository.lockByUuid(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (order.getBuyerUserId() == null || !order.getBuyerUserId().equals(buyerUserId)) {
            throw ApiException.notFound("Order not found");
        }
        return order;
    }

    private WholesaleOrder lockSupplierOrder(Long supplierUserId, UUID orderId) {
        WholesaleStore store = workspaceService.requireWritableStore(supplierUserId, StorePermission.ORDER_WRITE);
        WholesaleOrder order = orderRepository.lockByUuid(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (!order.getStoreId().equals(store.getId())) {
            throw ApiException.notFound("Order not found");
        }
        return order;
    }

    private static void requireStatus(WholesaleOrder order, String message, Status... allowed) {
        if (!Set.of(allowed).contains(order.getStatus())) {
            throw ApiException.conflict(message + " (current status: "
                    + order.getStatus().name().toLowerCase(Locale.ROOT) + ")");
        }
    }

    /** Clears return-side data from a previous return/exchange cycle (exchange shipment is kept). */
    private static void resetReturnCycle(WholesaleOrder order) {
        order.setReturnCourierName(null);
        order.setReturnTrackingNumber(null);
        order.setReturnTrackingUrl(null);
        order.setReturnShippedAt(null);
        order.setReturnReceivedAt(null);
        order.setProductCheckResult(null);
        order.setProductCheckNote(null);
        order.setProductCheckedAt(null);
        order.setRefundInitiatedAt(null);
        order.setRefundedAt(null);
        order.setRefundNote(null);
    }

    private StorageService.StoredFile storeReceipt(MultipartFile receipt) {
        if (receipt.getSize() > MAX_RECEIPT_BYTES) {
            throw ApiException.badRequest("Payment receipt must be 5 MB or smaller");
        }
        String contentType = receipt.getContentType() == null
                ? ""
                : receipt.getContentType().toLowerCase(Locale.ROOT);
        if (contentType.startsWith("application/pdf")) {
            try {
                return storageService.storeBytes(receipt.getBytes(), "application/pdf");
            } catch (IOException ex) {
                throw ApiException.badRequest("Could not read the payment receipt");
            }
        }
        return storageService.store(receipt);
    }

    private void deleteQuietly(String storageKey) {
        if (!StringUtils.hasText(storageKey)) {
            return;
        }
        try {
            storageService.delete(storageKey);
        } catch (RuntimeException ex) {
            log.debug("Could not delete stored file {}: {}", storageKey, ex.toString());
        }
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
