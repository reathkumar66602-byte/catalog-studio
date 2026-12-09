package com.catalogstudio.monitoring.service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformServiceErrorReporter {

    private final ServiceMonitoringService monitoringService;
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "platform-error-reporter");
        t.setDaemon(true);
        return t;
    });

    public void reportUnhandledException(
            String traceId,
            String requestMethod,
            String requestPath,
            Throwable exception
    ) {
        String exceptionClass = exception == null ? "UnknownException" : exception.getClass().getName();
        String message = exception == null || exception.getMessage() == null ? "" : exception.getMessage();
        String stackTrace = stackTraceOf(exception);
        String path = ((requestMethod == null ? "" : requestMethod + " ") + (requestPath == null ? "" : requestPath)).trim();

        executor.submit(() -> {
            try {
                monitoringService.recordError(new ServiceMonitoringService.ErrorReportPayload(
                        "platform-api",
                        traceId,
                        path,
                        exceptionClass,
                        message,
                        stackTrace
                ));
            } catch (Exception ex) {
                log.debug("Failed to record local platform exception: {}", ex.getMessage());
            }
        });
    }

    private static String stackTraceOf(Throwable ex) {
        if (ex == null) {
            return "";
        }
        StringWriter sw = new StringWriter();
        ex.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
