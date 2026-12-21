package com.catalogstudio.monitoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.catalogstudio.monitoring.entity.MonitoringAlertConfig;
import com.catalogstudio.monitoring.service.ServiceMonitoringService;
import org.junit.jupiter.api.Test;

class ServiceMonitoringMuteTest {

    @Test
    void meeshoWorkerIsMutedByDefaultList() {
        MonitoringAlertConfig config = new MonitoringAlertConfig();
        config.setMutedServices("meesho-browser-worker");

        assertTrue(ServiceMonitoringService.isServiceMuted(config, "meesho-browser-worker"));
        assertTrue(ServiceMonitoringService.isServiceMuted(config, "Meesho-Browser-Worker"));
        assertFalse(ServiceMonitoringService.isServiceMuted(config, "platform-api"));
    }

    @Test
    void normalizeMutedServicesDropsUnsafeNames() {
        assertEquals(
                "meesho-browser-worker,platform-api",
                ServiceMonitoringService.normalizeMutedServices(" Meesho-Browser-Worker, platform-api, ../bad, ")
        );
        assertEquals("", ServiceMonitoringService.normalizeMutedServices("  "));
    }
}
