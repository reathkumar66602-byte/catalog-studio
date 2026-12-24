package com.catalogstudio.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import com.catalogstudio.subscription.service.SubscriptionExpiryWindows;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SubscriptionExpiryWindowsTest {

    private final LocalDate today = LocalDate.of(2026, 12, 24);

    @Test
    void monthlyPlansEnterFifteenDaysBeforeExpiry() {
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("MONTHLY", today.plusDays(15), today)).isTrue();
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("MONTHLY", today.plusDays(16), today)).isFalse();
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("MONTHLY", today, today)).isTrue();
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("MONTHLY", today.minusDays(1), today)).isFalse();
    }

    @Test
    void longerTermsEnterOneMonthBeforeExpiry() {
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("QUARTERLY", today.plusMonths(1), today)).isTrue();
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("HALF_YEARLY", today.plusMonths(1).plusDays(1), today)).isFalse();
        assertThat(SubscriptionExpiryWindows.inNoticeWindow("YEARLY", today.plusDays(20), today)).isTrue();
        assertThat(SubscriptionExpiryWindows.daysLeft(today.plusDays(9), today)).isEqualTo(9);
    }
}
