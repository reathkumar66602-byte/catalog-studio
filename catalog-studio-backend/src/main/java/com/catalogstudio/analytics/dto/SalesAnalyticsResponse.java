package com.catalogstudio.analytics.dto;

import java.math.BigDecimal;
import java.util.List;

public record SalesAnalyticsResponse(
        int days,
        BigDecimal revenue,
        long unitsSold,
        long orderCount,
        long cancelledOrReturned,
        BigDecimal averageOrderValue,
        double returnCancelRate,
        int lowStockSkus,
        List<Point> dailyRevenue,
        List<NamedValue> byChannel,
        List<NamedValue> topSkus,
        List<NamedValue> byStatus,
        List<LowStockItem> lowStock
) {
    public record Point(String date, BigDecimal revenue, long orders, long units) {}

    public record NamedValue(String name, BigDecimal revenue, long orders, long units) {}

    public record LowStockItem(String sku, String productName, int available, int onHand, int reserved) {}
}
