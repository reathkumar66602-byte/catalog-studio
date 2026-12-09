package com.catalogstudio.monitoring.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.internal.InternalApiSupport;
import com.catalogstudio.monitoring.service.ServiceMonitoringService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/monitoring")
@RequiredArgsConstructor
public class InternalMonitoringController {

    private final InternalApiSupport internalApiSupport;
    private final ServiceMonitoringService monitoringService;

    @PostMapping("/errors")
    public ApiResponse<Boolean> reportError(
            @RequestBody ServiceMonitoringService.ErrorReportPayload payload,
            HttpServletRequest request
    ) {
        internalApiSupport.requireInternalKey(request);
        monitoringService.recordError(payload);
        return ApiResponse.ok(true);
    }
}
