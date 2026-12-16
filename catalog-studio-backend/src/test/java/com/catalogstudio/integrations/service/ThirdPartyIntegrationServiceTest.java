package com.catalogstudio.integrations.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ThirdPartyIntegrationServiceTest {

    @Test
    void balanceAlertUsesTwoThresholds() {
        assertEquals("UNKNOWN", ThirdPartyIntegrationService.balanceAlert(null, bd(10), bd(2)));
        assertEquals("CRITICAL", ThirdPartyIntegrationService.balanceAlert(bd(1), bd(10), bd(2)));
        assertEquals("WARNING", ThirdPartyIntegrationService.balanceAlert(bd(5), bd(10), bd(2)));
        assertEquals("OK", ThirdPartyIntegrationService.balanceAlert(bd(50), bd(10), bd(2)));
    }

    @Test
    void subscriptionAlertWindows() {
        assertEquals("UNKNOWN", ThirdPartyIntegrationService.subscriptionStatus(null).alert());
        assertNull(ThirdPartyIntegrationService.subscriptionStatus(null).daysUntil());

        assertEquals(
                "EXPIRED",
                ThirdPartyIntegrationService.subscriptionStatus(LocalDate.now().minusDays(1)).alert());
        assertEquals(
                "EXPIRING_SOON",
                ThirdPartyIntegrationService.subscriptionStatus(LocalDate.now().plusDays(10)).alert());
        assertEquals(
                "OK",
                ThirdPartyIntegrationService.subscriptionStatus(LocalDate.now().plusDays(90)).alert());
    }

    private static BigDecimal bd(int value) {
        return BigDecimal.valueOf(value);
    }
}
