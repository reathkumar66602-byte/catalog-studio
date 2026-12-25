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
        // Single aggregate row (no GROUP BY) so a seller with no store yet gets zeros instead of
        // an EmptyResultDataAccessException, and multiple stores owned by one user are summed.
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT
                    COUNT(o.id) AS total_bills,
                    COALESCE(SUM(o.taxable_amount) FILTER (WHERE o.bill_amounts_enc IS NULL), 0) AS total_taxable,
                    COALESCE(SUM(o.cgst_amount) FILTER (WHERE o.bill_amounts_enc IS NULL), 0) AS total_cgst,
                    COALESCE(SUM(o.sgst_amount) FILTER (WHERE o.bill_amounts_enc IS NULL), 0) AS total_sgst,
                    COALESCE(SUM(o.igst_amount) FILTER (WHERE o.bill_amounts_enc IS NULL), 0) AS total_igst,
                    COALESCE(SUM(o.grand_total) FILTER (WHERE o.bill_amounts_enc IS NULL), 0) AS total_billed,
                    COUNT(o.id) FILTER (WHERE o.bill_amounts_enc IS NOT NULL) AS sealed_bills,
                    (SELECT COALESCE(SUM(p.current_balance) FILTER (WHERE p.party_amounts_enc IS NULL), 0)
                     FROM wholesale_parties p
                     JOIN wholesale_stores ps ON ps.id = p.store_id
                     WHERE ps.owner_user_id = ?) AS total_receivable,
                    (SELECT COUNT(p.id)
                     FROM wholesale_parties p
                     JOIN wholesale_stores ps ON ps.id = p.store_id
                     WHERE ps.owner_user_id = ? AND p.party_amounts_enc IS NOT NULL) AS sealed_khata
                FROM wholesale_stores s
                LEFT JOIN wholesale_orders o
                  ON o.store_id = s.id AND o.status IN ('ACCEPTED', 'FULFILLED')
                WHERE s.owner_user_id = ?
                """, userId, userId, userId);
        Object sealed = row.get("sealed_bills");
        boolean vaultSealed = sealed instanceof Number number && number.longValue() > 0;
        Object sealedKhata = row.get("sealed_khata");
        boolean khataSealed = sealedKhata instanceof Number number && number.longValue() > 0;
        row.put("vault_sealed", vaultSealed);
        row.put("khata_sealed", khataSealed);
        if (vaultSealed) {
            row.put("total_taxable", null);
            row.put("total_cgst", null);
            row.put("total_sgst", null);
            row.put("total_igst", null);
            row.put("total_billed", null);
        }
        if (khataSealed) {
            row.put("total_receivable", null);
        }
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
