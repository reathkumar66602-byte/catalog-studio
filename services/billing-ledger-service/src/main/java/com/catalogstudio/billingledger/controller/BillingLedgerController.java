package com.catalogstudio.billingledger.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import java.math.BigDecimal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Isolated GST & Khata reporting endpoints. Heavy analytics queries run here instead of
 * competing with Live Stock / order booking threads in supplier-service.
 */
@RestController
@RequestMapping("/api/v1/billing-ledger")
@RequiredArgsConstructor
public class BillingLedgerController {

    private final JdbcTemplate jdbc;

    @GetMapping("/summary")
    public ApiResponse<Map<String, Object>> summary() {
        Long userId = SecurityUtils.currentUserId();
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT
                    COUNT(o.id) AS total_bills,
                    COALESCE(SUM(o.taxable_amount), 0) AS total_taxable,
                    COALESCE(SUM(o.cgst_amount), 0) AS total_cgst,
                    COALESCE(SUM(o.sgst_amount), 0) AS total_sgst,
                    COALESCE(SUM(o.igst_amount), 0) AS total_igst,
                    COALESCE(SUM(o.grand_total), 0) AS total_billed,
                    (SELECT COALESCE(SUM(p.current_balance), 0)
                     FROM wholesale_parties p
                     WHERE p.store_id = s.id) AS total_receivable
                FROM wholesale_stores s
                LEFT JOIN wholesale_orders o
                  ON o.store_id = s.id AND o.status IN ('ACCEPTED', 'FULFILLED')
                WHERE s.owner_user_id = ?
                GROUP BY s.id
                """, userId);
        return ApiResponse.ok(row);
    }

    @GetMapping("/health-info")
    public ApiResponse<Map<String, Object>> info() {
        return ApiResponse.ok(Map.of(
                "service", "billing-ledger-service",
                "status", "UP",
                "gstModes", new String[] {"INTRA_STATE", "INTER_STATE"},
                "defaultZero", BigDecimal.ZERO));
    }
}
