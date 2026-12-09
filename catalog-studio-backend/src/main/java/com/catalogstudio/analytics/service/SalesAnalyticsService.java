package com.catalogstudio.analytics.service;

import com.catalogstudio.analytics.dto.SalesAnalyticsResponse;
import com.catalogstudio.analytics.dto.SalesAnalyticsResponse.LowStockItem;
import com.catalogstudio.analytics.dto.SalesAnalyticsResponse.NamedValue;
import com.catalogstudio.analytics.dto.SalesAnalyticsResponse.Point;
import com.catalogstudio.inventory.entity.InventoryLevel;
import com.catalogstudio.inventory.repository.InventoryLevelRepository;
import com.catalogstudio.marketplace.entity.MarketplaceChannelOrder;
import com.catalogstudio.marketplace.oms.ChannelOrderPricing;
import com.catalogstudio.marketplace.repository.MarketplaceChannelOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SalesAnalyticsService {

    private static final Set<String> LOST = Set.of("CANCELLED", "CANCELED", "RETURNED", "RTO");
    private static final int LOW_STOCK_THRESHOLD = 10;

    private final MarketplaceChannelOrderRepository orderRepository;
    private final InventoryLevelRepository inventoryLevelRepository;

    @Transactional(readOnly = true)
    public SalesAnalyticsResponse forUser(Long userId, int days) {
        int window = Math.min(90, Math.max(7, days));
        Instant from = Instant.now().minus(window, ChronoUnit.DAYS);
        List<MarketplaceChannelOrder> orders = orderRepository.findByUserIdOrderByOrderedAtDesc(userId).stream()
                .filter(o -> o.getOrderedAt() != null && !o.getOrderedAt().isBefore(from))
                .toList();

        BigDecimal revenue = BigDecimal.ZERO;
        long units = 0;
        long count = 0;
        long lost = 0;
        long totalSeen = 0;

        Map<LocalDate, Agg> daily = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int i = window - 1; i >= 0; i--) {
            daily.put(today.minusDays(i), new Agg());
        }

        Map<String, Agg> byChannel = new HashMap<>();
        Map<String, Agg> bySku = new HashMap<>();
        Map<String, Agg> byStatus = new HashMap<>();

        for (MarketplaceChannelOrder order : orders) {
            totalSeen++;
            String status = norm(order.getStatus());
            boolean isLost = LOST.contains(status);
            if (isLost) {
                lost++;
            }

            int qty = order.getQuantity() == null ? 1 : Math.max(0, order.getQuantity());
            BigDecimal unit = order.getPrice() != null
                    ? order.getPrice()
                    : ChannelOrderPricing.fromRaw(order.getRawJson());
            BigDecimal line = unit == null
                    ? BigDecimal.ZERO
                    : unit.multiply(BigDecimal.valueOf(qty));
            if (!isLost) {
                revenue = revenue.add(line);
                units += qty;
                count++;
            }

            LocalDate day = order.getOrderedAt().atZone(ZoneOffset.UTC).toLocalDate();
            Agg dayAgg = daily.computeIfAbsent(day, ignored -> new Agg());
            if (!isLost) {
                dayAgg.add(line, qty);
            }

            byChannel.computeIfAbsent(norm(order.getMarketplace()), ignored -> new Agg())
                    .add(isLost ? BigDecimal.ZERO : line, isLost ? 0 : qty);
            String sku = order.getSku() == null || order.getSku().isBlank() ? "UNKNOWN" : order.getSku();
            bySku.computeIfAbsent(sku, ignored -> new Agg()).add(isLost ? BigDecimal.ZERO : line, isLost ? 0 : qty);
            byStatus.computeIfAbsent(status.isBlank() ? "UNKNOWN" : status, ignored -> new Agg())
                    .add(line, qty);
        }

        List<Point> dailyRevenue = new ArrayList<>();
        for (Map.Entry<LocalDate, Agg> entry : daily.entrySet()) {
            Agg a = entry.getValue();
            dailyRevenue.add(new Point(entry.getKey().toString(), money(a.revenue), a.orders, a.units));
        }

        BigDecimal aov = count == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : revenue.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        double returnCancelRate = totalSeen == 0 ? 0d : (lost * 100.0d) / totalSeen;

        List<LowStockItem> lowStock = inventoryLevelRepository.findAllForUser(userId).stream()
                .filter(level -> available(level) <= LOW_STOCK_THRESHOLD)
                .sorted(Comparator.comparingInt(SalesAnalyticsService::available))
                .limit(12)
                .map(level -> new LowStockItem(
                        level.getVariant().getSku(),
                        level.getVariant().getProduct() == null ? "" : level.getVariant().getProduct().getName(),
                        available(level),
                        level.getOnHand(),
                        level.getReserved()))
                .toList();

        return new SalesAnalyticsResponse(
                window,
                money(revenue),
                units,
                count,
                lost,
                aov,
                Math.round(returnCancelRate * 10.0d) / 10.0d,
                lowStock.size(),
                dailyRevenue,
                toNamed(byChannel, 8),
                toNamed(bySku, 8),
                toNamed(byStatus, 12),
                lowStock);
    }

    private static int available(InventoryLevel level) {
        return Math.max(0, level.getOnHand() - level.getReserved());
    }

    private static List<NamedValue> toNamed(Map<String, Agg> source, int limit) {
        return source.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Agg>>comparingLong(e -> e.getValue().orders).reversed()
                        .thenComparing(e -> e.getValue().revenue, Comparator.reverseOrder()))
                .limit(limit)
                .map(e -> new NamedValue(
                        e.getKey(), money(e.getValue().revenue), e.getValue().orders, e.getValue().units))
                .toList();
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String norm(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static final class Agg {
        private BigDecimal revenue = BigDecimal.ZERO;
        private long orders;
        private long units;

        void add(BigDecimal line, int qty) {
            revenue = revenue.add(line);
            orders++;
            units += qty;
        }
    }
}
