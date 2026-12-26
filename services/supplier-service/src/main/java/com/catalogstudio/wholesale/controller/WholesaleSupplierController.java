package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.AcceptOrderRequest;
import com.catalogstudio.wholesale.dto.BillEditRequest;
import com.catalogstudio.wholesale.dto.BillHistoryResponse;
import com.catalogstudio.wholesale.dto.CouponCreateRequest;
import com.catalogstudio.wholesale.dto.CouponResponse;
import com.catalogstudio.wholesale.dto.CouponUpdateRequest;
import com.catalogstudio.wholesale.dto.DeliveryAddressRequest;
import com.catalogstudio.wholesale.dto.DispatchOrderRequest;
import com.catalogstudio.wholesale.dto.GstLookupRequest;
import com.catalogstudio.wholesale.dto.GstLookupResponse;
import com.catalogstudio.wholesale.dto.ManualBillRequest;
import com.catalogstudio.wholesale.dto.OrderResponse;
import com.catalogstudio.wholesale.dto.OtpIssueResponse;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.dto.ProductAutofillResponse;
import com.catalogstudio.wholesale.dto.ProductCardResponse;
import com.catalogstudio.wholesale.dto.ProductCreateRequest;
import com.catalogstudio.wholesale.dto.ProductDetailResponse;
import com.catalogstudio.wholesale.dto.ProductCheckRequest;
import com.catalogstudio.wholesale.dto.ProductImageResponse;
import com.catalogstudio.wholesale.dto.ProductUpdateRequest;
import com.catalogstudio.wholesale.dto.RefundActionRequest;
import com.catalogstudio.wholesale.dto.RejectOrderRequest;
import com.catalogstudio.wholesale.dto.StockAdjustRequest;
import com.catalogstudio.wholesale.dto.StoreCreateRequest;
import com.catalogstudio.wholesale.dto.StoreDeletionRequest;
import com.catalogstudio.wholesale.dto.StoreMemberInviteRequest;
import com.catalogstudio.wholesale.dto.StoreMemberResponse;
import com.catalogstudio.wholesale.dto.StoreResponse;
import com.catalogstudio.wholesale.dto.StoreUpdateRequest;
import com.catalogstudio.wholesale.dto.SupplierBankOtpRequest;
import com.catalogstudio.wholesale.dto.VariantCell;
import com.catalogstudio.wholesale.dto.VariantInput;
import com.catalogstudio.wholesale.dto.VariantUpdateRequest;
import com.catalogstudio.wholesale.service.WholesaleBillHistoryService;
import com.catalogstudio.wholesale.service.WholesaleCouponService;
import com.catalogstudio.wholesale.service.WholesaleOrderLifecycleService;
import com.catalogstudio.wholesale.service.WholesaleOrderService;
import com.catalogstudio.wholesale.service.WholesaleProductAutofillService;
import com.catalogstudio.wholesale.service.WholesaleProductService;
import com.catalogstudio.wholesale.service.WholesaleStoreService;
import com.catalogstudio.wholesale.service.WholesaleStoreTeamService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/v1/wholesale/supplier")
@RequiredArgsConstructor
@Tag(name = "Wholesale supplier")
public class WholesaleSupplierController {

    private final WholesaleStoreService storeService;
    private final WholesaleStoreTeamService teamService;
    private final com.catalogstudio.wholesale.service.WholesaleStoreSeatService seatService;
    private final WholesaleProductService productService;
    private final WholesaleProductAutofillService autofillService;
    private final WholesaleOrderService orderService;
    private final WholesaleCouponService couponService;
    private final WholesaleBillHistoryService billHistoryService;
    private final WholesaleOrderLifecycleService lifecycleService;
    private final com.catalogstudio.wholesale.service.StoreSecurityService storeSecurityService;

    // --- store ----------------------------------------------------------------------------

    /** Masked proof that PAN and bank account are stored encrypted. Never returns the full account. */
    @GetMapping("/security")
    public ApiResponse<com.catalogstudio.wholesale.dto.StoreSecurityStatusResponse> security() {
        return ApiResponse.ok(storeSecurityService.status(SecurityUtils.currentUserId()));
    }

    /** Returns the supplier's store, or an empty payload when no store exists yet. */
    @GetMapping("/store")
    public ApiResponse<StoreResponse> store() {
        return storeService.getMyStore(SecurityUtils.currentUserId())
                .map(ApiResponse::ok)
                .orElseGet(() -> ApiResponse.ok("No store yet", null));
    }

    /**
     * Looks up GSTIN on gstinapi.in and returns the locked store name
     * (trade name if present, otherwise legal name).
     */
    @PostMapping("/gst/lookup")
    public ApiResponse<GstLookupResponse> lookupGst(@Valid @RequestBody GstLookupRequest request) {
        return ApiResponse.ok(
                "GST verified",
                storeService.lookupGst(SecurityUtils.currentUserId(), request));
    }

    @PostMapping("/store")
    public ApiResponse<StoreResponse> createStore(@Valid @RequestBody StoreCreateRequest request) {
        return ApiResponse.ok("Store created and GST verified", storeService.create(SecurityUtils.currentUserId(), request));
    }

    /** Emails an OTP required before bank details can be changed via {@code PUT /store}. */
    @PostMapping("/store/bank-otp")
    public ApiResponse<OtpIssueResponse> requestBankOtp(@Valid @RequestBody SupplierBankOtpRequest request) {
        return ApiResponse.ok(
                "OTP sent to your email",
                storeService.requestBankOtp(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/store")
    public ApiResponse<StoreResponse> updateStore(@Valid @RequestBody StoreUpdateRequest request) {
        return ApiResponse.ok("Store updated", storeService.update(SecurityUtils.currentUserId(), request));
    }

    @PostMapping("/store/deletion-request")
    public ApiResponse<StoreResponse> requestStoreDeletion(@Valid @RequestBody StoreDeletionRequest request) {
        return ApiResponse.ok(
                "Store scheduled for deletion",
                storeService.requestDeletion(SecurityUtils.currentUserId(), request));
    }

    @PostMapping("/store/deletion-revoke")
    public ApiResponse<StoreResponse> revokeStoreDeletion() {
        return ApiResponse.ok(
                "Store deletion revoked",
                storeService.revokeDeletion(SecurityUtils.currentUserId()));
    }

    // --- team -----------------------------------------------------------------------------

    @GetMapping("/team")
    public ApiResponse<List<StoreMemberResponse>> team() {
        return ApiResponse.ok(teamService.list(SecurityUtils.currentUserId()));
    }

    @PostMapping("/team")
    public ApiResponse<StoreMemberResponse> inviteTeamMember(@Valid @RequestBody StoreMemberInviteRequest request) {
        return ApiResponse.ok("Invitation sent", teamService.invite(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/team/{memberId}")
    public ApiResponse<StoreMemberResponse> updateTeamMember(
            @PathVariable UUID memberId,
            @RequestBody Map<String, String> body) {
        String role = body == null ? null : body.get("role");
        return ApiResponse.ok("Member updated", teamService.updateRole(SecurityUtils.currentUserId(), memberId, role));
    }

    @DeleteMapping("/team/{memberId}")
    public ApiResponse<Void> removeTeamMember(@PathVariable UUID memberId) {
        teamService.remove(SecurityUtils.currentUserId(), memberId);
        return ApiResponse.ok("Member removed", null);
    }

    @GetMapping("/team/quota")
    public ApiResponse<com.catalogstudio.wholesale.dto.StoreSeatQuotaResponse> teamQuota() {
        return ApiResponse.ok(seatService.quotaForOwner(SecurityUtils.currentUserId()));
    }

    @GetMapping("/team/seat-requests")
    public ApiResponse<java.util.List<com.catalogstudio.wholesale.dto.StoreSeatRequestResponse>> mySeatRequests() {
        return ApiResponse.ok(seatService.listOwnerRequests(SecurityUtils.currentUserId()));
    }

    @PostMapping("/team/seat-requests")
    public ApiResponse<com.catalogstudio.wholesale.dto.StoreSeatRequestResponse> createSeatRequest(
            @Valid @RequestBody com.catalogstudio.wholesale.dto.StoreSeatRequestCreate request
    ) {
        return ApiResponse.ok("Extra seat request sent to admin", seatService.createRequest(SecurityUtils.currentUserId(), request));
    }

    // --- products -------------------------------------------------------------------------

    @GetMapping("/products")
    public ApiResponse<PageResponse<ProductCardResponse>> products(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size
    ) {
        return ApiResponse.ok(productService.listMyProducts(SecurityUtils.currentUserId(), status, page, size));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<ProductDetailResponse> product(@PathVariable UUID id) {
        return ApiResponse.ok(productService.getMyProduct(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/products")
    public ApiResponse<ProductDetailResponse> createProduct(@Valid @RequestBody ProductCreateRequest request) {
        return ApiResponse.ok("Product created", productService.create(SecurityUtils.currentUserId(), request));
    }

    /**
     * AI vision autofill for the new-product form. Does not create a product —
     * only returns suggested title, category, description, details and colour.
     */
    @PostMapping(value = "/products/autofill", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ProductAutofillResponse> autofillProduct(
            @RequestParam("images") List<MultipartFile> images) {
        return ApiResponse.ok(
                "Product details suggested from photos",
                autofillService.autofill(SecurityUtils.currentUserId(), images));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<ProductDetailResponse> updateProduct(
            @PathVariable UUID id, @Valid @RequestBody ProductUpdateRequest request) {
        return ApiResponse.ok("Product updated", productService.update(SecurityUtils.currentUserId(), id, request));
    }

    @DeleteMapping("/products/{id}")
    public ApiResponse<ProductDetailResponse> archiveProduct(@PathVariable UUID id) {
        return ApiResponse.ok("Product archived", productService.archive(SecurityUtils.currentUserId(), id));
    }

    /** Hard delete + free photo storage. Fails if the product is on any order/bill. */
    @DeleteMapping("/products/{id}/permanent")
    public ApiResponse<Void> deleteProductPermanently(@PathVariable UUID id) {
        productService.deletePermanently(SecurityUtils.currentUserId(), id);
        return ApiResponse.okMessage("Product deleted permanently");
    }

    @PostMapping(value = "/products/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ProductImageResponse> uploadImage(
            @PathVariable UUID id,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String colorLabel
    ) {
        return ApiResponse.ok("Image uploaded",
                productService.addImage(SecurityUtils.currentUserId(), id, file, colorLabel));
    }

    @DeleteMapping("/products/{id}/images/{imageId}")
    public ApiResponse<Void> deleteImage(@PathVariable UUID id, @PathVariable UUID imageId) {
        productService.deleteImage(SecurityUtils.currentUserId(), id, imageId);
        return ApiResponse.okMessage("Image removed");
    }

    @PostMapping("/products/{id}/publish")
    public ApiResponse<ProductDetailResponse> publish(@PathVariable UUID id) {
        return ApiResponse.ok("Product published", productService.publish(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/products/{id}/unpublish")
    public ApiResponse<ProductDetailResponse> unpublish(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Removed from Live Stock", productService.unpublish(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/products/{id}/variants")
    public ApiResponse<VariantCell> addVariant(@PathVariable UUID id, @Valid @RequestBody VariantInput request) {
        return ApiResponse.ok("Variant added", productService.addVariant(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/variants/{id}/stock")
    public ApiResponse<VariantCell> adjustStock(@PathVariable UUID id, @Valid @RequestBody StockAdjustRequest request) {
        return ApiResponse.ok("Stock updated", productService.adjustStock(SecurityUtils.currentUserId(), id, request));
    }

    @PutMapping("/variants/{id}")
    public ApiResponse<VariantCell> updateVariant(
            @PathVariable UUID id, @Valid @RequestBody VariantUpdateRequest request) {
        return ApiResponse.ok("Variant updated", productService.updateVariant(SecurityUtils.currentUserId(), id, request));
    }

    @DeleteMapping("/variants/{id}")
    public ApiResponse<Void> deleteVariant(@PathVariable UUID id) {
        productService.deleteVariant(SecurityUtils.currentUserId(), id);
        return ApiResponse.okMessage("Variant removed");
    }

    // --- coupons --------------------------------------------------------------------------

    @GetMapping("/coupons")
    public ApiResponse<List<CouponResponse>> coupons() {
        return ApiResponse.ok(couponService.list(SecurityUtils.currentUserId()));
    }

    @PostMapping("/coupons")
    public ApiResponse<CouponResponse> createCoupon(@Valid @RequestBody CouponCreateRequest request) {
        return ApiResponse.ok("Coupon created", couponService.create(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/coupons/{id}")
    public ApiResponse<CouponResponse> updateCoupon(
            @PathVariable UUID id, @Valid @RequestBody CouponUpdateRequest request) {
        return ApiResponse.ok("Coupon updated", couponService.update(SecurityUtils.currentUserId(), id, request));
    }

    @DeleteMapping("/coupons/{id}")
    public ApiResponse<Void> deleteCoupon(@PathVariable UUID id) {
        couponService.delete(SecurityUtils.currentUserId(), id);
        return ApiResponse.okMessage("Coupon deactivated");
    }

    // --- orders ---------------------------------------------------------------------------

    @GetMapping("/orders")
    public ApiResponse<PageResponse<OrderResponse>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(orderService.listSupplierOrders(SecurityUtils.currentUserId(), status, page, size));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<OrderResponse> order(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.getSupplierOrder(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/orders/manual")
    public ApiResponse<OrderResponse> placeManualBill(@Valid @RequestBody ManualBillRequest request) {
        return ApiResponse.ok(
                "Manual bill created",
                orderService.placeManualBill(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/orders/{id}/bill.pdf")
    public ResponseEntity<byte[]> billPdf(@PathVariable UUID id) {
        byte[] pdf = orderService.getSupplierBillPdf(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bill.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/orders/{id}/accept")
    public ApiResponse<OrderResponse> accept(
            @PathVariable UUID id, @Valid @RequestBody(required = false) AcceptOrderRequest request) {
        return ApiResponse.ok("Order accepted", orderService.acceptOrder(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/reject")
    public ApiResponse<OrderResponse> reject(
            @PathVariable UUID id, @Valid @RequestBody(required = false) RejectOrderRequest request) {
        return ApiResponse.ok("Order rejected", orderService.rejectOrder(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/fulfill")
    public ApiResponse<OrderResponse> fulfill(@PathVariable UUID id) {
        return ApiResponse.ok("Order marked fulfilled", orderService.fulfillOrder(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/orders/{id}/dispatch")
    public ApiResponse<OrderResponse> dispatch(
            @PathVariable UUID id, @Valid @RequestBody DispatchOrderRequest request) {
        return ApiResponse.ok("Order dispatched", lifecycleService.dispatch(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/return/received")
    public ApiResponse<OrderResponse> returnReceived(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Return marked received",
                lifecycleService.markReturnReceived(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/orders/{id}/product-check")
    public ApiResponse<OrderResponse> productCheck(
            @PathVariable UUID id, @Valid @RequestBody ProductCheckRequest request) {
        return ApiResponse.ok(
                "Product check recorded",
                lifecycleService.productCheck(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/refund/initiate")
    public ApiResponse<OrderResponse> initiateRefund(
            @PathVariable UUID id, @Valid @RequestBody(required = false) RefundActionRequest request) {
        return ApiResponse.ok(
                "Refund initiated",
                lifecycleService.initiateRefund(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/refund/complete")
    public ApiResponse<OrderResponse> markRefunded(
            @PathVariable UUID id, @Valid @RequestBody(required = false) RefundActionRequest request) {
        return ApiResponse.ok(
                "Order marked refunded",
                lifecycleService.markRefunded(SecurityUtils.currentUserId(), id, request));
    }

    @PostMapping("/orders/{id}/exchange/ready-to-ship")
    public ApiResponse<OrderResponse> exchangeReadyToShip(@PathVariable UUID id) {
        return ApiResponse.ok(
                "Exchange ready to ship",
                lifecycleService.markExchangeReadyToShip(SecurityUtils.currentUserId(), id));
    }

    @PostMapping("/orders/{id}/exchange/dispatch")
    public ApiResponse<OrderResponse> dispatchExchange(
            @PathVariable UUID id, @Valid @RequestBody DispatchOrderRequest request) {
        return ApiResponse.ok(
                "Exchange dispatched",
                lifecycleService.dispatchExchange(SecurityUtils.currentUserId(), id, request));
    }

    @PutMapping("/orders/{id}/delivery-address")
    public ApiResponse<OrderResponse> updateDeliveryAddress(
            @PathVariable UUID id, @Valid @RequestBody DeliveryAddressRequest request) {
        return ApiResponse.ok(
                "Delivery address updated",
                orderService.updateSupplierDeliveryAddress(SecurityUtils.currentUserId(), id, request));
    }

    @PutMapping("/orders/{id}/bill")
    public ApiResponse<OrderResponse> editBill(@PathVariable UUID id, @Valid @RequestBody BillEditRequest request) {
        return ApiResponse.ok(
                "Bill updated",
                orderService.editBill(SecurityUtils.currentUserId(), id, request));
    }

    @GetMapping("/bills")
    public ApiResponse<BillHistoryResponse> bills(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(billHistoryService.supplierBills(SecurityUtils.currentUserId(), from, to, page, size));
    }

    @GetMapping("/bills/export.xlsx")
    public ResponseEntity<byte[]> exportBills(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to
    ) {
        byte[] bytes = billHistoryService.supplierBillsExcel(SecurityUtils.currentUserId(), from, to);
        String filename = "store-bills-" + LocalDate.now(WholesaleBillHistoryService.INDIA) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}