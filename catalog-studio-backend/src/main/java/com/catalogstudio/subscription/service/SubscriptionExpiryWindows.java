package com.catalogstudio.subscription.service;

import java.time.LocalDate;
import java.util.Locale;
import org.springframework.util.StringUtils;

/** Admin reminder windows: monthly plans enter 15 days out; longer terms enter 1 month out. */
public final class SubscriptionExpiryWindows {

    public static final int MONTHLY_NOTICE_DAYS = 15;

    private SubscriptionExpiryWindows() {}

    public static boolean monthly(String billingCycle) {
        String cycle = billingCycle == null ? "MONTHLY" : billingCycle.trim().toUpperCase(Locale.ROOT);
        return "MONTHLY".equals(cycle) || "MONTH".equals(cycle);
    }

    public static LocalDate monthlyUntil(LocalDate today) {
        return today.plusDays(MONTHLY_NOTICE_DAYS);
    }

    public static LocalDate longTermUntil(LocalDate today) {
        return today.plusMonths(1);
    }

    public static boolean inNoticeWindow(String billingCycle, LocalDate endDate, LocalDate today) {
        if (endDate == null || today == null || endDate.isBefore(today)) {
            return false;
        }
        LocalDate until = monthly(billingCycle) ? monthlyUntil(today) : longTermUntil(today);
        return !endDate.isAfter(until);
    }

    public static long daysLeft(LocalDate endDate, LocalDate today) {
        if (endDate == null || today == null) {
            return 0;
        }
        return Math.max(0, endDate.toEpochDay() - today.toEpochDay());
    }

    public static String normalizeCategory(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "ALL";
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if ("STORE".equals(value) || "SELLER".equals(value) || "ALL".equals(value)) {
            return value;
        }
        return "ALL";
    }
}
