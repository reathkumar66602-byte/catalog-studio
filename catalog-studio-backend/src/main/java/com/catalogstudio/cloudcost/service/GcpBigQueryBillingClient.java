package com.catalogstudio.cloudcost.service;

import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.DailyCost;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.InvoiceBill;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.ProjectCost;
import com.catalogstudio.cloudcost.dto.CloudCostDashboardResponse.ServiceCost;
import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@RequiredArgsConstructor
public class GcpBigQueryBillingClient {

    private final GcpAccessTokenProvider tokenProvider;
    private final ObjectMapper objectMapper;
    private final RestClient restClient = RestClient.create();

    public Optional<String> resolveTableId(
            CatalogStudioProperties.CloudCost.BigQueryExport cfg,
            String quotaProjectId
    ) throws Exception {
        if (cfg.tableId() != null && !cfg.tableId().isBlank()) {
            return Optional.of(cfg.tableId().trim());
        }
        String token = tokenProvider.accessToken();
        String body = restClient.get()
                .uri("https://bigquery.googleapis.com/bigquery/v2/projects/{project}/datasets/{dataset}/tables",
                        cfg.projectId(), cfg.datasetId())
                .header("Authorization", "Bearer " + token)
                .header("x-goog-user-project", quotaProjectId)
                .retrieve()
                .body(String.class);
        JsonNode tables = objectMapper.readTree(body == null ? "{}" : body).path("tables");
        if (!tables.isArray()) {
            return Optional.empty();
        }
        String resourceTable = null;
        String standardTable = null;
        for (JsonNode table : tables) {
            String id = table.path("tableReference").path("tableId").asText("");
            if (id.startsWith("gcp_billing_export_resource_v1_")) {
                resourceTable = id;
            } else if (id.startsWith("gcp_billing_export_v1_")) {
                standardTable = id;
            }
        }
        // Prefer detailed/resource export when present; fall back to standard.
        if (resourceTable != null) {
            return Optional.of(resourceTable);
        }
        if (standardTable != null) {
            return Optional.of(standardTable);
        }
        return Optional.empty();
    }

    public CostBundle queryCosts(
            CatalogStudioProperties.CloudCost.BigQueryExport cfg,
            String tableId,
            String quotaProjectId,
            List<CatalogStudioProperties.CloudCost.TrackedProject> projects
    ) throws Exception {
        String fqTable = String.format("`%s.%s.%s`", cfg.projectId(), cfg.datasetId(), tableId);
        String projectFilter = buildProjectFilter(projects);

        // Annual window starts Sep 1 of the budget year; also covers previous calendar month.
        String sql = """
                WITH base AS (
                  SELECT
                    project.id AS project_id,
                    IFNULL(project.name, project.id) AS project_name,
                    service.description AS service,
                    DATE(usage_start_time) AS usage_date,
                    cost,
                    IFNULL((SELECT SUM(c.amount) FROM UNNEST(credits) c), 0) AS credit_amount
                  FROM %s
                  WHERE usage_start_time >= TIMESTAMP('2026-09-01')
                    %s
                )
                SELECT 'project' AS kind, project_id AS k1, project_name AS k2, '' AS k3,
                       SUM(cost) AS cost, SUM(credit_amount) AS credits
                FROM base
                WHERE usage_date >= DATE_TRUNC(CURRENT_DATE(), MONTH)
                GROUP BY project_id, project_name
                UNION ALL
                SELECT 'service', service, '', '',
                       SUM(cost), SUM(credit_amount)
                FROM base
                WHERE usage_date >= DATE_TRUNC(CURRENT_DATE(), MONTH)
                GROUP BY service
                UNION ALL
                SELECT 'daily', CAST(usage_date AS STRING), '', '',
                       SUM(cost), SUM(credit_amount)
                FROM base
                WHERE usage_date >= DATE_TRUNC(CURRENT_DATE(), MONTH)
                GROUP BY usage_date
                UNION ALL
                SELECT 'prev_month', '', '', '',
                       SUM(cost), SUM(credit_amount)
                FROM base
                WHERE usage_date >= DATE_SUB(DATE_TRUNC(CURRENT_DATE(), MONTH), INTERVAL 1 MONTH)
                  AND usage_date < DATE_TRUNC(CURRENT_DATE(), MONTH)
                UNION ALL
                SELECT 'annual', '', '', '',
                       SUM(cost), SUM(credit_amount)
                FROM base
                """.formatted(fqTable, projectFilter);

        JsonNode rows = runQuery(cfg.projectId(), quotaProjectId, sql);
        return parse(rows, projects);
    }

    public List<InvoiceBill> queryInvoices(
            CatalogStudioProperties.CloudCost.BigQueryExport cfg,
            String tableId,
            String quotaProjectId
    ) throws Exception {
        String fqTable = String.format("`%s.%s.%s`", cfg.projectId(), cfg.datasetId(), tableId);
        String sql = """
                SELECT
                  IFNULL(invoice.month, '') AS invoice_month,
                  SUM(cost) AS gross_cost,
                  SUM(IFNULL((SELECT SUM(c.amount) FROM UNNEST(credits) c), 0)) AS credits,
                  SUM(CASE WHEN cost_type = 'tax' THEN cost ELSE 0 END) AS tax
                FROM %s
                WHERE usage_start_time >= TIMESTAMP('2025-01-01')
                GROUP BY invoice_month
                ORDER BY invoice_month
                """.formatted(fqTable);

        JsonNode rows = runQuery(cfg.projectId(), quotaProjectId, sql);
        List<InvoiceBill> invoices = new ArrayList<>();
        String currentMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        if (rows != null && rows.isArray()) {
            for (JsonNode row : rows) {
                JsonNode f = row.path("f");
                String month = cell(f, 0);
                BigDecimal gross = decimal(cell(f, 1));
                BigDecimal credits = decimal(cell(f, 2));
                BigDecimal tax = decimal(cell(f, 3));
                boolean running = currentMonth.equals(month) || month == null || month.isBlank();
                invoices.add(new InvoiceBill(
                        month,
                        running && (month == null || month.isBlank()) ? "Current month (running)" : invoicePeriodLabel(month),
                        gross,
                        tax,
                        credits,
                        gross.add(credits),
                        running
                ));
            }
        }
        return invoices;
    }

    public List<DailyCost> queryDaily(
            CatalogStudioProperties.CloudCost.BigQueryExport cfg,
            String tableId,
            String quotaProjectId,
            List<CatalogStudioProperties.CloudCost.TrackedProject> projects
    ) throws Exception {
        String fqTable = String.format("`%s.%s.%s`", cfg.projectId(), cfg.datasetId(), tableId);
        String projectFilter = buildProjectFilter(projects);
        String sql = """
                SELECT CAST(DATE(usage_start_time) AS STRING) AS usage_date,
                       SUM(cost) AS cost
                FROM %s
                WHERE usage_start_time >= TIMESTAMP(DATE_TRUNC(CURRENT_DATE(), MONTH))
                  %s
                GROUP BY usage_date
                ORDER BY usage_date
                """.formatted(fqTable, projectFilter);
        JsonNode rows = runQuery(cfg.projectId(), quotaProjectId, sql);
        List<DailyCost> daily = new ArrayList<>();
        if (rows != null && rows.isArray()) {
            for (JsonNode row : rows) {
                JsonNode f = row.path("f");
                daily.add(new DailyCost(cell(f, 0), decimal(cell(f, 1))));
            }
        }
        daily.sort((a, b) -> a.date().compareTo(b.date()));
        return daily;
    }

    private String buildProjectFilter(List<CatalogStudioProperties.CloudCost.TrackedProject> projects) {
        if (projects == null || projects.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(" AND project.id IN (");
        for (int i = 0; i < projects.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('\'').append(projects.get(i).id().replace("'", "")).append('\'');
        }
        sb.append(')');
        return sb.toString();
    }

    private JsonNode runQuery(String projectId, String quotaProjectId, String sql) throws Exception {
        String token = tokenProvider.accessToken();
        String payload = objectMapper.createObjectNode()
                .put("query", sql)
                .put("useLegacySql", false)
                .put("timeoutMs", 60000)
                .put("maxResults", 10000)
                .toString();
        String body = restClient.post()
                .uri("https://bigquery.googleapis.com/bigquery/v2/projects/{project}/queries", projectId)
                .header("Authorization", "Bearer " + token)
                .header("x-goog-user-project", quotaProjectId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
        if (root.path("error").has("message")) {
            throw new IllegalStateException(root.path("error").path("message").asText("BigQuery query failed"));
        }
        String jobId = root.path("jobReference").path("jobId").asText("");
        String location = root.path("jobReference").path("location").asText("");
        if (!root.path("jobComplete").asBoolean(true)) {
            if (jobId.isBlank()) {
                throw new IllegalStateException("BigQuery query did not complete in time");
            }
            root = waitForQuery(projectId, quotaProjectId, jobId, location, token);
        }
        ArrayNode rows = objectMapper.createArrayNode();
        appendRows(rows, root.path("rows"));
        String pageToken = root.path("pageToken").asText("");
        int pages = 0;
        while (!pageToken.isBlank() && !jobId.isBlank() && pages < 20) {
            root = getQueryResults(projectId, quotaProjectId, jobId, location, pageToken, token);
            appendRows(rows, root.path("rows"));
            pageToken = root.path("pageToken").asText("");
            pages++;
        }
        return rows;
    }

    private JsonNode getQueryResults(
            String projectId,
            String quotaProjectId,
            String jobId,
            String location,
            String pageToken,
            String token
    ) throws Exception {
        String body = restClient.get()
                .uri(uriBuilder -> {
                    var builder = uriBuilder
                            .scheme("https")
                            .host("bigquery.googleapis.com")
                            .path("/bigquery/v2/projects/{project}/queries/{jobId}")
                            .queryParam("maxResults", 10000)
                            .queryParam("timeoutMs", 60000);
                    if (location != null && !location.isBlank()) {
                        builder.queryParam("location", location);
                    }
                    if (pageToken != null && !pageToken.isBlank()) {
                        builder.queryParam("pageToken", pageToken);
                    }
                    return builder.build(projectId, jobId);
                })
                .header("Authorization", "Bearer " + token)
                .header("x-goog-user-project", quotaProjectId)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
        if (root.path("error").has("message")) {
            throw new IllegalStateException(root.path("error").path("message").asText("BigQuery query failed"));
        }
        return root;
    }

    private JsonNode waitForQuery(
            String projectId,
            String quotaProjectId,
            String jobId,
            String location,
            String token
    ) throws Exception {
        JsonNode root = objectMapper.createObjectNode();
        for (int attempt = 0; attempt < 8; attempt++) {
            root = getQueryResults(projectId, quotaProjectId, jobId, location, null, token);
            if (root.path("jobComplete").asBoolean(false)) {
                return root;
            }
            Thread.sleep(1000L);
        }
        throw new IllegalStateException("BigQuery query did not complete in time");
    }

    private static void appendRows(ArrayNode target, JsonNode rows) {
        if (rows != null && rows.isArray()) {
            for (JsonNode row : rows) {
                target.add(row);
            }
        }
    }

    private CostBundle parse(JsonNode rows, List<CatalogStudioProperties.CloudCost.TrackedProject> projects) {
        List<ProjectCost> projectCosts = new ArrayList<>();
        List<ServiceCost> serviceCosts = new ArrayList<>();
        List<DailyCost> dailyCosts = new ArrayList<>();
        BigDecimal previousMonth = BigDecimal.ZERO;
        BigDecimal annual = BigDecimal.ZERO;

        if (rows != null && rows.isArray()) {
            for (JsonNode row : rows) {
                JsonNode f = row.path("f");
                String kind = cell(f, 0);
                String k1 = cell(f, 1);
                String k2 = cell(f, 2);
                BigDecimal cost = decimal(cell(f, 4));
                BigDecimal credits = decimal(cell(f, 5));
                BigDecimal net = cost.add(credits);
                switch (kind) {
                    case "project" -> {
                        String note = noteFor(projects, k1);
                        projectCosts.add(new ProjectCost(k1, blankTo(k2, k1), note, cost, net));
                    }
                    case "service" -> serviceCosts.add(new ServiceCost(blankTo(k1, "Unknown"), cost, credits, net));
                    case "daily" -> dailyCosts.add(new DailyCost(k1, cost));
                    case "prev_month" -> previousMonth = cost;
                    case "annual" -> annual = cost;
                    default -> {
                    }
                }
            }
        }

        projectCosts.sort((a, b) -> b.cost().compareTo(a.cost()));
        serviceCosts.sort((a, b) -> b.cost().compareTo(a.cost()));
        dailyCosts.sort((a, b) -> a.date().compareTo(b.date()));
        return new CostBundle(projectCosts, serviceCosts, dailyCosts, previousMonth, annual);
    }

    private static String noteFor(List<CatalogStudioProperties.CloudCost.TrackedProject> projects, String id) {
        if (projects == null) {
            return "";
        }
        return projects.stream()
                .filter(p -> id.equals(p.id()))
                .map(CatalogStudioProperties.CloudCost.TrackedProject::note)
                .findFirst()
                .orElse("");
    }

    private static String cell(JsonNode f, int index) {
        if (f == null || !f.isArray() || f.size() <= index) {
            return "";
        }
        return f.get(index).path("v").asText("");
    }

    private static BigDecimal decimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String invoicePeriodLabel(String yyyymm) {
        if (yyyymm == null || yyyymm.length() != 6) {
            return yyyymm == null || yyyymm.isBlank() ? "Unknown invoice" : yyyymm;
        }
        try {
            LocalDate month = LocalDate.of(
                    Integer.parseInt(yyyymm.substring(0, 4)),
                    Integer.parseInt(yyyymm.substring(4, 6)),
                    1
            );
            return month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH));
        } catch (Exception ex) {
            return yyyymm;
        }
    }

    public record CostBundle(
            List<ProjectCost> projects,
            List<ServiceCost> services,
            List<DailyCost> daily,
            BigDecimal previousMonth,
            BigDecimal annualSpend
    ) {}
}
