package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.PaymentStatus;
import com.catalogstudio.promocampaign.entity.PromoCampaignPayment;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.repository.PromoCampaignPaymentRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.subscription.entity.BillingSettings;
import com.catalogstudio.subscription.service.BillingSettingsService;
import com.catalogstudio.user.entity.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PromoCampaignInvoiceService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Set<PaymentStatus> BILLABLE = EnumSet.of(
            PaymentStatus.PAID,
            PaymentStatus.REFUND_PENDING,
            PaymentStatus.REFUNDED,
            PaymentStatus.REFUND_FAILED);

    private final PromoCampaignPaymentRepository paymentRepository;
    private final PromoCampaignService promoCampaignService;
    private final BillingSettingsService billingSettingsService;

    @Transactional(readOnly = true)
    public List<PromoCampaignPayment> listMineBillable() {
        Long userId = SecurityUtils.currentUserId();
        return paymentRepository.findByRequest_Requester_IdAndStatusInOrderByCreatedAtDesc(userId, BILLABLE);
    }

    @Transactional(readOnly = true)
    public String renderInvoiceHtml(UUID campaignId) {
        PromoCampaignRequest request = promoCampaignService.requireOwned(campaignId);
        PromoCampaignPayment payment = paymentRepository
                .findFirstByRequest_IdAndStatusInOrderByCreatedAtDesc(request.getId(), List.copyOf(BILLABLE))
                .orElseThrow(() -> ApiException.notFound("No paid invoice for this campaign"));
        return render(request, payment);
    }

    @Transactional(readOnly = true)
    public String renderInvoiceHtmlForPayment(UUID paymentId) {
        PromoCampaignPayment payment = paymentRepository.findByUuid(paymentId)
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
        PromoCampaignRequest request = payment.getRequest();
        Long currentId = SecurityUtils.currentUserId();
        boolean owner = request.getRequester() != null && currentId.equals(request.getRequester().getId());
        if (!owner && !SecurityUtils.currentUser().isStaff()) {
            throw ApiException.forbidden("Not your payment");
        }
        if (!BILLABLE.contains(payment.getStatus())) {
            throw ApiException.badRequest("Invoice is only available after successful payment");
        }
        return render(request, payment);
    }

    private String render(PromoCampaignRequest request, PromoCampaignPayment payment) {
        BillingSettings billing = billingSettingsService.current();
        String legal = StringUtils.hasText(billing.getCompanyLegalName())
                ? billing.getCompanyLegalName() : "Catalog Studio";
        String parent = StringUtils.hasText(billing.getParentCompanyName())
                ? billing.getParentCompanyName() : "Shritaji";
        String gstin = StringUtils.hasText(billing.getCompanyGstin())
                ? billing.getCompanyGstin() : "19CMZPM0096H1ZA";
        String invoice = invoiceNumber(payment);
        User payer = request.getRequester();
        BigDecimal platform = nz(request.getPlatformCostInr());
        BigDecimal profit = nz(request.getProfitInr());
        BigDecimal fee = nz(request.getPlatformFeeInr());
        BigDecimal gst = nz(request.getGstInr());
        BigDecimal payable = nz(payment.getAmountInr() != null ? payment.getAmountInr() : request.getPayableInr());
        BigDecimal discount = nz(payment.getDiscountAmount());
        BigDecimal taxable = platform.add(profit).add(fee).setScale(2, RoundingMode.HALF_UP);
        String paidAt = payment.getPaidAt() == null ? "—" : payment.getPaidAt().toString();
        String discountLine = discount.signum() > 0
                ? "<tr><td>" + (StringUtils.hasText(payment.getCouponCode())
                ? "Referral / Reward coupon (" + esc(payment.getCouponCode()) + ")"
                : "Discount")
                + "</td><td style=\"color:#b45309\">-₹" + money(discount) + "</td></tr>"
                : "";
        String refundLine = payment.getRefundId() == null ? ""
                : "<tr><td>Refund</td><td>" + esc(payment.getStatus().name()) + " · "
                + esc(payment.getRefundId()) + " · ₹" + money(payment.getRefundAmountInr()) + "</td></tr>";

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="utf-8"/>
                  <title>Tax Invoice %s</title>
                  <style>
                    body{font-family:Segoe UI,Arial,sans-serif;color:#0f172a;margin:32px;background:#f8fafc}
                    .card{max-width:720px;margin:0 auto;background:#fff;border:1px solid #e2e8f0;border-radius:16px;padding:28px}
                    .head{display:flex;justify-content:space-between;gap:16px;align-items:flex-start}
                    h1{margin:0;font-size:22px} .muted{color:#64748b;font-size:13px}
                    .tag{display:inline-block;margin-top:6px;padding:3px 8px;border-radius:6px;background:#f1f5f9;color:#334155;font-size:11px;font-weight:600}
                    table{width:100%%;border-collapse:collapse;margin-top:20px}
                    td{padding:8px 0;border-bottom:1px solid #f1f5f9;font-size:14px}
                    td:last-child{text-align:right;font-variant-numeric:tabular-nums}
                    .total{font-weight:700;font-size:16px}
                    .badge{display:inline-block;margin-top:8px;padding:4px 10px;border-radius:999px;background:#ecfdf5;color:#0f766e;font-size:12px}
                    .foot{margin-top:28px;padding-top:16px;border-top:1px solid #e2e8f0}
                    @media print{body{margin:0;background:#fff}.card{border:none}}
                  </style>
                </head>
                <body>
                  <div class="card">
                    <div class="head">
                      <div>
                        <h1>%s</h1>
                        <p class="muted" style="margin:6px 0 0">A product of %s</p>
                        <span class="tag">TAX INVOICE · PROMOTED CAMPAIGN</span>
                      </div>
                      <div style="text-align:right">
                        <p class="muted" style="margin:0">GSTIN</p>
                        <p style="margin:4px 0 0;font-weight:600">%s</p>
                      </div>
                    </div>
                    <p class="badge">%s · %s</p>
                    <table>
                      <tr><td>Invoice number</td><td>%s</td></tr>
                      <tr><td>Paid at</td><td>%s</td></tr>
                      <tr><td>Billed to</td><td>%s</td></tr>
                      <tr><td>Campaign</td><td>%s</td></tr>
                      <tr><td>Kind / channels</td><td>%s · %s</td></tr>
                      <tr><td>Audience</td><td>%s</td></tr>
                      <tr><td>Provider / delivery cost</td><td>₹%s</td></tr>
                      <tr><td>Company profit</td><td>₹%s</td></tr>
                      <tr><td>Platform fee</td><td>₹%s</td></tr>
                      <tr><td>Taxable value</td><td>₹%s</td></tr>
                      <tr><td>GST (%s%%)</td><td>₹%s</td></tr>
                      %s
                      <tr><td class="total">Total paid</td><td class="total">₹%s</td></tr>
                      <tr><td>Cashfree order</td><td>%s</td></tr>
                      %s
                    </table>
                    <div class="foot">
                      <p class="muted" style="margin:0">Issued by %s. Parent company: %s.</p>
                      <p class="muted" style="margin:8px 0 0">Computer-generated tax invoice for Catalog Studio promoted campaign services.</p>
                    </div>
                  </div>
                  <script>window.onload=function(){window.print()}</script>
                </body>
                </html>
                """.formatted(
                esc(invoice),
                esc(legal),
                esc(parent),
                esc(gstin),
                esc(payment.getStatus().name()),
                esc(payment.getProvider()),
                esc(invoice),
                esc(paidAt),
                esc(payer == null ? "" : payer.getEmail()),
                esc(StringUtils.hasText(request.getName()) ? request.getName() : request.getUuid().toString()),
                esc(request.getKind().name()),
                esc(request.getChannelsCsv()),
                esc(request.getAudienceBand()),
                money(platform),
                money(profit),
                money(fee),
                money(taxable),
                money(request.getGstRate()),
                money(gst),
                discountLine,
                money(payable),
                esc(payment.getOrderId()),
                refundLine,
                esc(legal),
                esc(parent)
        );
    }

    private static String invoiceNumber(PromoCampaignPayment payment) {
        String day = payment.getPaidAt() == null
                ? DAY.format(java.time.LocalDate.now())
                : DAY.format(payment.getPaidAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate());
        return "PC-" + day + "-" + payment.getId();
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String money(BigDecimal value) {
        return nz(value).toPlainString();
    }

    private static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
