package com.catalogstudio.monitoring.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.monitoring.entity.MonitoringAlertConfig;
import com.catalogstudio.monitoring.entity.ServiceHealthStatus;
import com.catalogstudio.monitoring.entity.ServiceIncidentLog;
import com.catalogstudio.monitoring.service.MonitoringAlertDispatcher;
import com.catalogstudio.monitoring.service.ServiceMonitoringService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/monitoring")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Monitoring")
public class AdminMonitoringController {

    private final ServiceMonitoringService monitoringService;

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(monitoringService.overview());
    }

    @PostMapping("/check-now")
    public ApiResponse<List<ServiceHealthStatus>> checkNow() {
        return ApiResponse.ok(monitoringService.checkAllServices());
    }

    @GetMapping("/incidents")
    public ApiResponse<Page<ServiceIncidentLog>> incidents(
            @RequestParam(defaultValue = "ALL") String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        return ApiResponse.ok(monitoringService.incidents(type, page, size));
    }

    @PostMapping("/incidents/{id}/resolve")
    public ApiResponse<ServiceIncidentLog> resolve(@PathVariable Long id) {
        return ApiResponse.ok(monitoringService.resolveIncident(id));
    }

    @PutMapping("/config")
    public ApiResponse<MonitoringAlertConfig> updateConfig(@RequestBody MonitoringAlertConfig config) {
        return ApiResponse.ok(monitoringService.updateConfig(config));
    }

    @PostMapping("/test-alert")
    public ApiResponse<MonitoringAlertDispatcher.DispatchResult> testAlert() {
        return ApiResponse.ok(monitoringService.sendTestAlert());
    }
}
