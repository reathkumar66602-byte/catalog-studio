package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.BillHistoryResponse;
import com.catalogstudio.wholesale.dto.BuyerRefundBankOtpRequest;
import com.catalogstudio.wholesale.dto.ConfirmGoodsReceiptRequest;
import com.catalogstudio.wholesale.dto.DeliveryAddressRequest;
import com.catalogstudio.wholesale.dto.GoodsReceiptResponse;
import com.catalogstudio.wholesale.dto.OrderPreviewRequest;
import com.catalogstudio.wholesale.dto.OrderPreviewResponse;
import com.catalogstudio.wholesale.dto.OrderResponse;
import com.catalogstudio.wholesale.dto.OtpIssueResponse;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.dto.PlaceOrderRequest;
import com.catalogstudio.wholesale.dto.ReturnRequestDto;
import com.catalogstudio.wholesale.dto.ReturnShipRequest;
import com.catalogstudio.wholesale.service.GoodsReceiptService;
import com.catalogstudio.wholesale.service.WholesaleBillHistoryService;
import com.catalogstudio.wholesale.service.WholesaleOrderLifecycleService;
import com.catalogstudio.wholesale.service.WholesaleOrderService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/wholesale/buyer")
@RequiredArgsConstructor
@Tag(name = "Wholesale buyer")
public class WholesaleBuyerController {

    private final WholesaleOrderService orderService;
    private final WholesaleBillHistoryService billHistoryService;
    private final GoodsReceiptService goodsReceiptService;
    private final WholesaleOrderLifecycleService lifecycleService;

    @PostMapping("/orders/preview")
    public ApiResponse<OrderPreviewResponse> previewOrder(@Valid @RequestBody OrderPreviewRequest request) {
        return ApiResponse.ok(orderService.previewOrder(
                SecurityUtils.currentUserId(), request.toPlaceOrderRequest()));
    }

    @PostMapping("/orders")
    public ApiResponse<OrderResponse> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        return ApiResponse.ok("Order placed", orderService.placeOrder(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/orders")
    public ApiResponse<PageResponse<OrderResponse>> orders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(orderService.listBuyerOrders(SecurityUtils.currentUserId(), page, size));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<OrderResponse> order(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.getBuyerOrder(SecurityUtils.currentUserId(), id));
    }

    @GetMapping("/orders/{id}/bill.pdf")
    public ResponseEntity<byte[]> billPdf(@PathVariable UUID id) {
        byte[] pdf = orderService.getBuyerBillPdf(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bill.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PutMapping("/orders/{id}/delivery-address")
    public ApiResponse<OrderResponse> updateDeliveryAddress(
            @PathVariable UUID id, @Valid @RequestBody DeliveryAddressRequest request) {
        return ApiResponse.ok(
                "Delivery address updated",
                orderService.updateBuyerDeliveryAddress(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/cancel")
    public ApiResponse<OrderResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.ok("Order cancelled", orderService.cancelOrder(SecurityUtils.currentUserId(), id));
    }

    @PostMapping(value = "/orders/{id}/payment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<OrderResponse> submitPayment(
            @PathVariable UUID id,
            @RequestParam("paymentConfirmationNote") String paymentConfirmationNote,
            @RequestParam("calledSupplierConfirmed") boolean calledSupplierConfirmed,
            @RequestPart(value = "receipt", required = false) MultipartFile receipt
    ) {
        return ApiResponse.ok(
                "Payment submitted",
                lifecycleService.submitPayment(
                        SecurityUtils.currentUserId(), id, paymentConfirmationNote, calledSupplierConfirmed, receipt));
    }

    @PostMapping("/orders/{id}/refund-bank/otp")
    public ApiResponse<OtpIssueResponse> requestRefundBankOtp(
            @PathVariable UUID id, @Valid @RequestBody BuyerRefundBankOtpRequest request) {
        return ApiResponse.ok(
                "OTP sent to your email",
                lifecycleService.requestRefundBankOtp(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/return")
    public ApiResponse<OrderResponse> requestReturn(
            @PathVariable UUID id, @Valid @RequestBody ReturnRequestDto request) {
        return ApiResponse.ok(
                "Request submitted",
                lifecycleService.requestReturn(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/return/ship")
    public ApiResponse<OrderResponse> shipReturn(
            @PathVariable UUID id, @Valid @RequestBody ReturnShipRequest request) {
        return ApiResponse.ok(
                "Return shipment saved",
                lifecycleService.shipReturn(SecurityUtils.currentUserId(), id, request));
    }

    @GetMapping("/orders/{id}/goods-receipt")
    public ApiResponse<GoodsReceiptResponse> goodsReceipt(@PathVariable UUID id) {
        return ApiResponse.ok(goodsReceiptService.get(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/orders/{id}/goods-receipt")
    public ApiResponse<GoodsReceiptResponse> confirmGoodsReceipt(
            @PathVariable UUID id,
            @Valid @RequestBody ConfirmGoodsReceiptRequest request
    ) {
        return ApiResponse.ok(
                "Accepted quantities added to your inventory",
                goodsReceiptService.confirm(SecurityUtils.currentUserId(), id, request));
    }

    @GetMapping("/bills")
    public ApiResponse<BillHistoryResponse> bills(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(billHistoryService.buyerBills(SecurityUtils.currentUserId(), from, to, page, size));
    }

    @GetMapping("/bills/export.xlsx")
    public ResponseEntity<byte[]> exportBills(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to
    ) {
        byte[] bytes = billHistoryService.buyerBillsExcel(SecurityUtils.currentUserId(), from, to);
        String filename = "my-bills-" + LocalDate.now(WholesaleBillHistoryService.INDIA) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}