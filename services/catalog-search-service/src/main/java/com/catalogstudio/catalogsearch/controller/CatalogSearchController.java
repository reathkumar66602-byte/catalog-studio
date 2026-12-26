package com.catalogstudio.catalogsearch.controller;

import com.catalogstudio.common.api.ApiResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * High-throughput read-only Live Stock browse & search endpoints backed by Read Replica,
 * pg_trgm GIN indexes, and slice pagination (no COUNT(*)).
 */
@RestController
@RequestMapping("/api/v1/catalog-search")
@RequiredArgsConstructor
public class CatalogSearchController {

    private final JdbcTemplate jdbc;

    @Cacheable("live-categories")
    @GetMapping("/categories")
    public ApiResponse<List<Map<String, Object>>> categories() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT uuid AS id, name, slug, sort_order, product_count
                FROM wholesale_categories
                WHERE status = 'ACTIVE'
                ORDER BY sort_order ASC, name ASC
                """);
        return ApiResponse.ok(rows);
    }

    @GetMapping("/products")
    public ApiResponse<Map<String, Object>> products(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 60);
        int offset = safePage * safeSize;

        StringBuilder sql = new StringBuilder("""
                SELECT p.uuid AS id, p.title, p.slug, p.product_code, p.min_price, p.max_price,
                       p.mrp, p.min_order_qty, p.min_order_amount, p.total_stock, p.booked_count, p.primary_image_url,
                       s.store_name, s.city, c.slug AS category_slug
                FROM wholesale_products p
                JOIN wholesale_stores s ON s.id = p.store_id AND s.status = 'ACTIVE'
                JOIN wholesale_categories c ON c.id = p.category_id
                WHERE p.status = 'ACTIVE'
                """);
        List<Object> params = new ArrayList<>();

        if (StringUtils.hasText(category)) {
            sql.append(" AND c.slug = ?");
            params.add(category.trim());
        }
        if (StringUtils.hasText(q)) {
            String term = "%" + q.trim() + "%";
            sql.append(" AND (p.title ILIKE ? OR p.product_code ILIKE ?)");
            params.add(term);
            params.add(term);
        }

        sql.append(" ORDER BY p.created_at DESC, p.id DESC LIMIT ? OFFSET ?");
        params.add(safeSize + 1);
        params.add(offset);

        List<Map<String, Object>> fetched = jdbc.queryForList(sql.toString(), params.toArray());
        boolean hasNext = fetched.size() > safeSize;
        List<Map<String, Object>> items = hasNext ? fetched.subList(0, safeSize) : fetched;

        return ApiResponse.ok(Map.of(
                "items", items,
                "page", safePage,
                "size", safeSize,
                "hasNext", hasNext));
    }
}
