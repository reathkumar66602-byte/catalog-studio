package com.catalogstudio.promocampaign.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.promocampaign.dto.AudiencePreviewRequest;
import com.catalogstudio.promocampaign.dto.AudiencePreviewResponse;
import com.catalogstudio.promocampaign.dto.AudienceUserSearchResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignAnalyticsResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignPageResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignCheckoutRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignPaymentResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignTestSendRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignTestSendResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignUpsertRequest;
import com.catalogstudio.promocampaign.dto.PromoCopySuggestRequest;
import com.catalogstudio.promocampaign.dto.PromoCopySuggestResponse;
import com.catalogstudio.promocampaign.dto.PromoSmsPreviewRequest;
import com.catalogstudio.promocampaign.dto.PromoSmsPreviewResponse;
import com.catalogstudio.promocampaign.service.PromoCampaignAnalyticsService;
import com.catalogstudio.promocampaign.service.PromoCampaignChannelStatus;
import com.catalogstudio.promocampaign.service.PromoCampaignAudienceService;
import com.catalogstudio.promocampaign.service.PromoCampaignCopySuggestService;
import com.catalogstudio.promocampaign.service.PromoCampaignInvoiceService;
import com.catalogstudio.promocampaign.service.PromoCampaignMapper;
import com.catalogstudio.promocampaign.service.PromoCampaignService;
import com.catalogstudio.promocampaign.service.PromoCampaignTestSendService;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/v1/promo-campaigns")
@RequiredArgsConstructor
public class PromoCampaignController {

    private final PromoCampaignService promoCampaignService;
    private final PromoCampaignAudienceService audienceService;
    private final PromoCampaignAnalyticsService analyticsService;
    private final PromoCampaignInvoiceService invoiceService;
    private final PromoCampaignChannelStatus channelStatus;
    private final PromoCampaignTestSendService testSendService;
    private final PromoCampaignCopySuggestService copySuggestService;

    @GetMapping("/capabilities")
    public ApiResponse<Map<String, Object>> capabilities() {
        return ApiResponse.ok(Map.of(
                "channels", channelStatus.capabilities()
        ));
    }

    @PostMapping("/quote")
    public ApiResponse<PromoCampaignQuoteResponse> quote(@Valid @RequestBody PromoCampaignQuoteRequest request) {
        return ApiResponse.ok(promoCampaignService.quote(request));
    }

    @PostMapping("/audience/preview")
    public ApiResponse<AudiencePreviewResponse> previewAudience(
            @Valid @RequestBody AudiencePreviewRequest request
    ) {
        return ApiResponse.ok(audienceService.preview(request));
    }

    @GetMapping("/audience/users")
    public ApiResponse<AudienceUserSearchResponse> searchAudienceUsers(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(audienceService.searchUsers(q, page, size));
    }

    @PostMapping("/audience/resolve-contacts")
    public ApiResponse<AudienceUserSearchResponse> resolveAudienceContacts(
            @RequestBody Map<String, Object> body
    ) {
        Object raw = body == null ? null : body.get("lines");
        List<String> lines = new java.util.ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    lines.add(String.valueOf(item));
                }
            }
        } else if (raw instanceof String text) {
            lines.add(text);
        }
        return ApiResponse.ok(audienceService.resolveContacts(lines));
    }

    @PostMapping("/test-send")
    public ApiResponse<PromoCampaignTestSendResponse> testSend(
            @Valid @RequestBody PromoCampaignTestSendRequest request
    ) {
        return ApiResponse.ok("Test send completed", testSendService.sendToSelf(request));
    }

    @PostMapping("/sms/preview")
    public ApiResponse<PromoSmsPreviewResponse> previewSms(
            @Valid @RequestBody PromoSmsPreviewRequest request
    ) {
        return ApiResponse.ok(promoCampaignService.previewSms(request));
    }

    @PostMapping("/copy/suggest")
    public ApiResponse<PromoCopySuggestResponse> suggestCopy(
            @Valid @RequestBody PromoCopySuggestRequest request
    ) {
        return ApiResponse.ok("Professional copy suggestions ready", copySuggestService.suggest(request));
    }

    @GetMapping("/analytics")
    public ApiResponse<PromoCampaignAnalyticsResponse> analytics() {
        return ApiResponse.ok(analyticsService.mine());
    }

    @GetMapping("/payments")
    public ApiResponse<List<Map<String, Object>>> payments() {
        return ApiResponse.ok(invoiceService.listMineBillable().stream().map(payment -> {
            Map<String, Object> row = new LinkedHashMap<>();
            PromoCampaignPaymentResponse mapped = PromoCampaignMapper.payment(payment);
            row.put("payment", mapped);
            row.put("campaignId", payment.getRequest().getUuid());
            row.put("campaignName", payment.getRequest().getName());
            row.put("campaignKind", payment.getRequest().getKind().name());
            row.put("campaignStatus", payment.getRequest().getStatus().name());
            return row;
        }).toList());
    }

    @GetMapping(value = "/payments/{paymentId}/invoice", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> paymentInvoice(@PathVariable UUID paymentId) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(invoiceService.renderInvoiceHtmlForPayment(paymentId));
    }

    @GetMapping
    public ApiResponse<List<PromoCampaignResponse>> listMine() {
        return ApiResponse.ok(promoCampaignService.listMine());
    }

    @GetMapping("/history")
    public ApiResponse<PromoCampaignPageResponse> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status
    ) {
        List<String> statuses = new java.util.ArrayList<>();
        if (status != null && !status.isBlank()) {
            for (String part : status.split(",")) {
                if (part != null && !part.isBlank()) {
                    statuses.add(part.trim());
                }
            }
        }
        return ApiResponse.ok(promoCampaignService.listMinePaged(page, size, statuses));
    }

    @GetMapping(value = "/{id}/invoice", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> campaignInvoice(@PathVariable UUID id) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(invoiceService.renderInvoiceHtml(id));
    }

    @PostMapping
    public ApiResponse<PromoCampaignResponse> create(@Valid @RequestBody PromoCampaignUpsertRequest request) {
        return ApiResponse.ok("Campaign request saved", promoCampaignService.create(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<PromoCampaignResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(promoCampaignService.getMine(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<PromoCampaignResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PromoCampaignUpsertRequest request
    ) {
        return ApiResponse.ok("Campaign request updated", promoCampaignService.update(id, request));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<PromoCampaignResponse> submit(@PathVariable UUID id) {
        return ApiResponse.ok("Submitted for approval", promoCampaignService.submit(id));
    }

    @PostMapping("/{id}/checkout")
    public ApiResponse<PromoCampaignResponse> checkout(
            @PathVariable UUID id,
            @RequestBody(required = false) PromoCampaignCheckoutRequest body
    ) {
        String phone = body == null ? null : body.customerPhone();
        String coupon = body == null ? null : body.couponCode();
        return ApiResponse.ok(
                "Payment session ready",
                promoCampaignService.checkout(id, phone, coupon));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<PromoCampaignResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.ok("Cancelled", promoCampaignService.cancel(id));
    }

    @PostMapping(value = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PromoCampaignResponse> uploadImage(
            @PathVariable UUID id,
            @RequestPart("file") MultipartFile file
    ) {
        return ApiResponse.ok("Image uploaded", promoCampaignService.uploadImage(id, file));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ApiResponse<PromoCampaignResponse> deleteImage(
            @PathVariable UUID id,
            @PathVariable UUID imageId
    ) {
        return ApiResponse.ok("Image removed", promoCampaignService.deleteImage(id, imageId));
    }
}
