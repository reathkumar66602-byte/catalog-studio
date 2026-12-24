package com.catalogstudio.cloudcost.service;

import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.BalanceSnapshot;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.BudgetStatus;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.DailyCost;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.ExportStatus;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.InvoiceBill;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.PaymentRow;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.PaymentSummary;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.ProjectCost;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.ServiceCost;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.Summary;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.TrackedResource;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.WalletSummary;
import com.catalogstudio.cloudcost.dto.GcpCloudBalanceRequest;
import com.catalogstudio.cloudcost.dto.GcpCloudPaymentRequest;
import com.catalogstudio.cloudcost.entity.GcpCloudBillingBalance;
import com.catalogstudio.cloudcost.entity.GcpCloudPayment;
import com.catalogstudio.cloudcost.repository.GcpCloudBillingBalanceRepository;
import com.catalogstudio.cloudcost.repository.GcpCloudPaymentRepository;
import com.catalogstudio.cloudcost.service.GcpBigQueryBillingClient.CostBundle;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudCostService {

    private static final Set<String> PAYMENT_METHODS = Set.of("UPI", "CARD", "BANK", "NETBANKING", "OTHER");
    private static final Duration DASHBOARD_CACHE_TTL = Duration.ofMinutes(2);

    private final CatalogStudioProperties properties;
    private final GcpBudgetClient budgetClient;
    private final GcpBigQueryBillingClient bigQueryBillingClient;
    private final GcpCloudPaymentRepository paymentRepository;
    private final GcpCloudBillingBalanceRepository balanceRepository;
    private final Object dashboardLock = new Object();
    private volatile CachedDashboard dashboardCache;

    public CloudCostDashboardResponse dashboard() {
        return dashboard(false);
    }

    public CloudCostDashboardResponse dashboard(boolean refresh) {
        CachedDashboard cached = dashboardCache;
        if (!refresh && cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return cached.response();
        }
        synchronized (dashboardLock) {
            cached = dashboardCache;
            if (!refresh && cached != null && cached.expiresAt().isAfter(Instant.now())) {
                return cached.response();
            }
            CloudCostDashboardResponse response = loadDashboard();
            dashboardCache = new CachedDashboard(response, Instant.now().plus(DASHBOARD_CACHE_TTL));
            return response;
        }
    }

    private CloudCostDashboardResponse loadDashboard() {
        CatalogStudioProperties.CloudCost cfg = properties.cloudCost();
        if (cfg == null || !cfg.enabled()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Cloud cost dashboard is disabled");
        }

        List<CatalogStudioProperties.CloudCost.TrackedProject> tracked = trackedProjects(cfg);
        CatalogStudioProperties.CloudCost.BigQueryExport bq = cfg.bigQuery();

        BudgetLoad budgetLoad;
        BillingLoad billingLoad;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<BudgetLoad> budgetsFuture = CompletableFuture.supplyAsync(() -> loadBudgets(cfg), executor);
            CompletableFuture<BillingLoad> billingFuture = CompletableFuture.supplyAsync(() -> loadBilling(cfg, bq, tracked), executor);
            budgetLoad = budgetsFuture.join();
            billingLoad = billingFuture.join();
        }

        List<BudgetStatus> budgets = budgetLoad.budgets();
        String budgetError = budgetLoad.error();
        String tableId = billingLoad.tableId();
        boolean tableReady = billingLoad.tableReady();
        CostBundle costs = billingLoad.costs();
        String costError = billingLoad.costError();
        List<InvoiceBill> invoices = billingLoad.invoices();

        List<ProjectCost> projectCosts = costs != null ? costs.projects() : placeholderProjects(tracked);
        List<ServiceCost> services = costs != null ? costs.services() : List.of();
        List<DailyCost> daily = costs != null ? costs.daily() : List.of();
        if ((daily == null || daily.isEmpty()) && tableReady && tableId != null && bq != null) {
            try {
                List<DailyCost> dedicatedDaily = bigQueryBillingClient.queryDaily(bq, tableId, cfg.quotaProjectId(), tracked);
                if (dedicatedDaily != null && !dedicatedDaily.isEmpty()) {
                    daily = dedicatedDaily;
                }
            } catch (Exception dailyEx) {
                log.warn("Cloud cost daily spend unavailable: {}", dailyEx.toString());
            }
        }

        BigDecimal mtd = projectCosts.stream()
                .map(ProjectCost::cost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal previous = costs != null ? costs.previousMonth() : BigDecimal.ZERO;
        BigDecimal annualSpend = costs != null ? costs.annualSpend() : mtd;
        BigDecimal annualBudget = BigDecimal.valueOf(cfg.annualBudgetInr());
        BigDecimal remaining = annualBudget.subtract(annualSpend).max(BigDecimal.ZERO);
        BigDecimal percentChange = percentChange(mtd, previous);
        BigDecimal forecast = forecastMonth(mtd, daily);

        String status;
        String message;
        if (costs != null) {
            status = "OK";
            message = "Live usage from BigQuery billing export + budgets.";
        } else if (tableReady) {
            status = "PARTIAL";
            message = "Export table found but query failed: " + nullToEmpty(costError);
        } else if (bq != null && bq.enabled()) {
            status = "WAITING_FOR_EXPORT";
            message = "BigQuery dataset is ready, but the billing export table is not there yet. "
                    + "Enable Billing export (standard usage cost) to dataset gcp_billing_export in project "
                    + bq.projectId() + ". First rows usually appear within a few hours (up to 24h). "
                    + (budgetError != null ? "Budgets: " + budgetError : "Budgets loaded where possible.");
        } else {
            status = "BUDGETS_ONLY";
            message = "BigQuery export is disabled. Showing budgets and tracked resources only.";
        }
        if (budgetError != null) {
            message = message + " Budget API: " + budgetError;
        }

        ExportStatus exportStatus = new ExportStatus(
                bq != null && bq.enabled(),
                bq == null ? "" : bq.projectId(),
                bq == null ? "" : bq.datasetId(),
                tableId == null ? "" : tableId,
                tableReady,
                "Console: Billing → Billing export → Standard usage cost → dataset gcp_billing_export"
        );

        Summary summary = new Summary(
                round(mtd),
                round(previous),
                percentChange,
                annualBudget,
                round(annualSpend),
                round(remaining),
                round(forecast)
        );

        List<PaymentRow> paymentRows = paymentRepository.findAllByOrderByPaidOnDescIdDesc().stream()
                .map(this::toPaymentRow)
                .toList();
        PaymentSummary paymentSummary = paymentSummary(invoices, paymentRows);
        BalanceSnapshot balance = balanceSnapshot(paymentSummary);
        WalletSummary wallet = walletSummary(invoices, paymentSummary, mtd, annualSpend);

        return new CloudCostDashboardResponse(
                true,
                status,
                message,
                cfg.currencyCode(),
                cfg.billingAccountId(),
                Instant.now(),
                summary,
                projectCosts,
                services,
                daily,
                budgets,
                defaultResources(tracked),
                exportStatus,
                paymentSummary,
                invoices,
                paymentRows,
                balance,
                budgetError,
                wallet
        );
    }

    @Transactional
    public PaymentRow addPayment(GcpCloudPaymentRequest request) {
        CatalogStudioProperties.CloudCost cfg = requireEnabled();
        if (request.paidOn() == null) {
            throw ApiException.badRequest("Payment date is required");
        }
        if (request.paidOn().isAfter(LocalDate.now().plusDays(1))) {
            throw ApiException.badRequest("Payment date cannot be in the future");
        }
        if (request.amount() == null || request.amount().compareTo(new BigDecimal("0.01")) < 0) {
            throw ApiException.badRequest("Payment amount must be at least 0.01");
        }
        if (request.amount().compareTo(new BigDecimal("1000000")) > 0) {
            throw ApiException.badRequest("Payment amount is too large");
        }

        GcpCloudPayment row = new GcpCloudPayment();
        row.setPaidOn(request.paidOn());
        row.setAmount(round(request.amount()));
        row.setCurrency(cfg.currencyCode() == null || cfg.currencyCode().isBlank() ? "INR" : cfg.currencyCode());
        row.setMethod(normalizeMethod(request.method()));
        row.setReference(trimTo(request.reference(), 120));
        row.setNotes(trimTo(request.notes(), 2000));
        row.setCreatedAt(Instant.now());
        PaymentRow saved = toPaymentRow(paymentRepository.save(row));
        invalidateDashboardCache();
        return saved;
    }

    @Transactional
    public void deletePayment(Long id) {
        requireEnabled();
        if (id == null || !paymentRepository.existsById(id)) {
            throw ApiException.notFound("Payment not found");
        }
        paymentRepository.deleteById(id);
        invalidateDashboardCache();
    }

    @Transactional
    public BalanceSnapshot saveBalance(GcpCloudBalanceRequest request) {
        requireEnabled();
        if (request.remainingBalance() == null) {
            throw ApiException.badRequest("Remaining balance is required");
        }
        if (request.remainingBalance().abs().compareTo(new BigDecimal("10000000")) > 0) {
            throw ApiException.badRequest("Remaining balance is too large");
        }
        GcpCloudBillingBalance row = balanceRepository.findById(1).orElseGet(() -> {
            GcpCloudBillingBalance created = new GcpCloudBillingBalance();
            created.setId(1);
            return created;
        });
        row.setRemainingBalance(round(request.remainingBalance()));
        row.setAsOf(request.asOf() == null ? LocalDate.now() : request.asOf());
        row.setNotes(trimTo(request.notes(), 2000));
        row.setUpdatedAt(Instant.now());
        balanceRepository.save(row);
        invalidateDashboardCache();
        return new BalanceSnapshot(
                row.getRemainingBalance(),
                row.getAsOf(),
                row.getNotes(),
                row.getUpdatedAt(),
                "CONSOLE"
        );
    }

    private BudgetLoad loadBudgets(CatalogStudioProperties.CloudCost cfg) {
        try {
            return new BudgetLoad(budgetClient.listBudgets(cfg.billingAccountId(), cfg.quotaProjectId()), null);
        } catch (Exception ex) {
            log.warn("Cloud cost budgets unavailable: {}", ex.toString());
            return new BudgetLoad(List.of(), ex.getMessage());
        }
    }

    private BillingLoad loadBilling(
            CatalogStudioProperties.CloudCost cfg,
            CatalogStudioProperties.CloudCost.BigQueryExport bq,
            List<CatalogStudioProperties.CloudCost.TrackedProject> tracked
    ) {
        if (bq == null || !bq.enabled()) {
            return new BillingLoad(null, false, null, null, List.of());
        }
        try {
            Optional<String> resolved = bigQueryBillingClient.resolveTableId(bq, cfg.quotaProjectId());
            if (resolved.isEmpty()) {
                return new BillingLoad(null, false, null, null, List.of());
            }
            String tableId = resolved.get();
            CostBundle costs = null;
            String costError = null;
            List<InvoiceBill> invoices = List.of();
            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                CompletableFuture<CostBundle> costsFuture = CompletableFuture.supplyAsync(() -> {
                    try {
                        return bigQueryBillingClient.queryCosts(bq, tableId, cfg.quotaProjectId(), tracked);
                    } catch (Exception ex) {
                        throw new IllegalStateException(ex.getMessage(), ex);
                    }
                }, executor);
                CompletableFuture<List<InvoiceBill>> invoicesFuture = CompletableFuture.supplyAsync(() -> {
                    try {
                        return bigQueryBillingClient.queryInvoices(bq, tableId, cfg.quotaProjectId());
                    } catch (Exception ex) {
                        log.warn("Cloud cost invoice totals unavailable: {}", ex.toString());
                        return List.of();
                    }
                }, executor);
                try {
                    costs = costsFuture.join();
                } catch (Exception ex) {
                    costError = rootMessage(ex);
                    log.warn("Cloud cost BigQuery unavailable: {}", ex.toString());
                }
                invoices = invoicesFuture.join();
            }
            return new BillingLoad(tableId, true, costs, costError, invoices);
        } catch (Exception ex) {
            log.warn("Cloud cost BigQuery unavailable: {}", ex.toString());
            return new BillingLoad(null, false, null, ex.getMessage(), List.of());
        }
    }

    private void invalidateDashboardCache() {
        dashboardCache = null;
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getMessage();
    }

    private CatalogStudioProperties.CloudCost requireEnabled() {
        CatalogStudioProperties.CloudCost cfg = properties.cloudCost();
        if (cfg == null || !cfg.enabled()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Cloud cost dashboard is disabled");
        }
        return cfg;
    }

    private PaymentSummary paymentSummary(List<InvoiceBill> invoices, List<PaymentRow> payments) {
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        for (InvoiceBill invoice : invoices) {
            gross = gross.add(nvl(invoice.grossCost()));
            credits = credits.add(nvl(invoice.credits()));
            tax = tax.add(nvl(invoice.tax()));
            net = net.add(nvl(invoice.netCost()));
        }
        BigDecimal loggedPaid = payments.stream()
                .map(PaymentRow::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = loggedPaid.max(closedInvoiceTotal(invoices));
        BigDecimal billed = net.add(tax);
        BigDecimal computedRemaining = paid.subtract(billed);
        BigDecimal amountDue = billed.subtract(paid).max(BigDecimal.ZERO);
        return new PaymentSummary(
                round(gross),
                round(credits),
                round(tax),
                round(net),
                round(paid),
                round(computedRemaining),
                round(amountDue)
        );
    }

    private WalletSummary walletSummary(
            List<InvoiceBill> invoices,
            PaymentSummary payments,
            BigDecimal monthToDate,
            BigDecimal annualSpend
    ) {
        BigDecimal currentMonthBill = BigDecimal.ZERO;
        boolean foundCurrent = false;
        for (InvoiceBill invoice : invoices) {
            if (invoice.currentMonth()) {
                currentMonthBill = currentMonthBill.add(payable(invoice));
                foundCurrent = true;
            }
        }
        if (!foundCurrent) {
            currentMonthBill = nvl(monthToDate);
        }
        BigDecimal totalBills = nvl(payments.totalBilledNet()).add(nvl(payments.totalBilledTax()));
        if (totalBills.compareTo(BigDecimal.ZERO) == 0) {
            totalBills = nvl(annualSpend).compareTo(BigDecimal.ZERO) > 0 ? nvl(annualSpend) : nvl(monthToDate);
        }
        BigDecimal totalPaid = nvl(payments.totalPaid()).max(closedInvoiceTotal(invoices));
        BigDecimal remaining = totalPaid.subtract(totalBills);
        BigDecimal amountDue = totalBills.subtract(totalPaid).max(BigDecimal.ZERO);
        return new WalletSummary(
                round(currentMonthBill),
                round(totalBills),
                round(totalPaid),
                round(remaining),
                round(amountDue)
        );
    }

    private static BigDecimal closedInvoiceTotal(List<InvoiceBill> invoices) {
        BigDecimal closed = BigDecimal.ZERO;
        if (invoices == null) {
            return closed;
        }
        for (InvoiceBill invoice : invoices) {
            if (!invoice.currentMonth()) {
                closed = closed.add(payable(invoice));
            }
        }
        return closed;
    }

    private static BigDecimal payable(InvoiceBill invoice) {
        return nvl(invoice.netCost()).add(nvl(invoice.tax()));
    }

    private BalanceSnapshot balanceSnapshot(PaymentSummary summary) {
        // Google does not publish remaining wallet/credit on a public API.
        // Remaining is always reconstructed from recorded payments minus live GCP invoice totals.
        Optional<GcpCloudBillingBalance> saved = balanceRepository.findById(1);
        String notes = "Auto from total paid till date minus live GCP invoice totals.";
        if (saved.isPresent() && saved.get().getNotes() != null && !saved.get().getNotes().isBlank()) {
            notes = saved.get().getNotes();
        }
        return new BalanceSnapshot(
                summary.computedRemaining(),
                LocalDate.now(),
                notes,
                Instant.now(),
                "GCP_AUTO"
        );
    }

    private PaymentRow toPaymentRow(GcpCloudPayment row) {
        return new PaymentRow(
                row.getId(),
                row.getPaidOn(),
                round(row.getAmount()),
                row.getCurrency(),
                row.getMethod(),
                row.getReference(),
                row.getNotes(),
                row.getCreatedAt()
        );
    }

    private static String normalizeMethod(String method) {
        String value = method == null ? "" : method.trim().toUpperCase(Locale.ROOT);
        if (value.isBlank()) {
            return "OTHER";
        }
        if (!PAYMENT_METHODS.contains(value)) {
            throw ApiException.badRequest("Payment method must be UPI, CARD, BANK, NETBANKING, or OTHER");
        }
        return value;
    }

    private static String trimTo(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private List<CatalogStudioProperties.CloudCost.TrackedProject> trackedProjects(
            CatalogStudioProperties.CloudCost cfg
    ) {
        if (cfg.projects() != null && !cfg.projects().isEmpty()) {
            return cfg.projects();
        }
        return List.of(
                new CatalogStudioProperties.CloudCost.TrackedProject(
                        "catalog-studio-prod",
                        "Catalog Studio Prod",
                        "e2-medium VM in Mumbai. Postgres runs in Docker on the VM (no Cloud SQL line)."
                ),
                new CatalogStudioProperties.CloudCost.TrackedProject(
                        "think2win-461613",
                        "Think2Win",
                        "Cloud Run + Cloud SQL (think2win-db-sg) + Redis."
                )
        );
    }

    private List<ProjectCost> placeholderProjects(List<CatalogStudioProperties.CloudCost.TrackedProject> tracked) {
        List<ProjectCost> out = new ArrayList<>();
        for (CatalogStudioProperties.CloudCost.TrackedProject p : tracked) {
            out.add(new ProjectCost(p.id(), p.name(), p.note(), BigDecimal.ZERO, BigDecimal.ZERO));
        }
        return out;
    }

    private List<TrackedResource> defaultResources(List<CatalogStudioProperties.CloudCost.TrackedProject> tracked) {
        List<TrackedResource> out = new ArrayList<>();
        for (CatalogStudioProperties.CloudCost.TrackedProject p : tracked) {
            if ("catalog-studio-prod".equals(p.id())) {
                out.add(new TrackedResource(p.id(), "Compute Engine", "catalog-studio-vm", "e2-medium · asia-south1 · 50GB disk"));
                out.add(new TrackedResource(p.id(), "Database", "Docker Postgres", "On VM — billed as Compute Engine, not Cloud SQL"));
            } else if ("think2win-461613".equals(p.id())) {
                out.add(new TrackedResource(p.id(), "Cloud SQL", "think2win-db-sg", "Postgres 16 · db-f1-micro · asia-southeast1 · 10GB SSD"));
                out.add(new TrackedResource(p.id(), "Cloud Run", "think2win-api / shritaji-web", "API + web services"));
                out.add(new TrackedResource(p.id(), "Memorystore", "Redis", "Basic M1 · Singapore"));
            }
        }
        return out;
    }

    private static BigDecimal percentChange(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return current != null && current.compareTo(BigDecimal.ZERO) > 0
                    ? BigDecimal.valueOf(100)
                    : BigDecimal.ZERO;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal forecastMonth(BigDecimal mtd, List<DailyCost> daily) {
        int day = LocalDate.now().getDayOfMonth();
        int daysInMonth = LocalDate.now().lengthOfMonth();
        if (day <= 0 || mtd == null) {
            return BigDecimal.ZERO;
        }
        if (daily != null && !daily.isEmpty()) {
            return mtd.multiply(BigDecimal.valueOf(daysInMonth))
                    .divide(BigDecimal.valueOf(day), 2, RoundingMode.HALF_UP);
        }
        return mtd.multiply(BigDecimal.valueOf(daysInMonth))
                .divide(BigDecimal.valueOf(day), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal round(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private record CachedDashboard(CloudCostDashboardResponse response, Instant expiresAt) {}

    private record BudgetLoad(List<BudgetStatus> budgets, String error) {}

    private record BillingLoad(
            String tableId,
            boolean tableReady,
            CostBundle costs,
            String costError,
            List<InvoiceBill> invoices
    ) {}
}
