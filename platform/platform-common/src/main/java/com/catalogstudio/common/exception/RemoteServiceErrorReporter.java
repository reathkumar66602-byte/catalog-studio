package com.catalogstudio.common.exception;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Reports unhandled exceptions from downstream microservices (supplier-service, support-service)
 * to platform-api's internal monitoring endpoint asynchronously so HTTP responses are never delayed.
 */
@Slf4j
@Component
@ConditionalOnMissingBean(ServiceErrorReporter.class)
@ConditionalOnProperty(name = "catalogstudio.monitoring.remote-report-enabled", havingValue = "true")
public class RemoteServiceErrorReporter implements ServiceErrorReporter {

    private final String platformBaseUrl;
    private final String internalApiKey;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "error-reporter");
        t.setDaemon(true);
        return t;
    });

    public RemoteServiceErrorReporter(
            @Value("${PLATFORM_BASE_URL:http://platform-api:8082}") String platformBaseUrl,
            @Value("${catalogstudio.modules.internal-api-key:${INTERNAL_API_KEY:catalog-studio-internal}}") String internalApiKey
    ) {
        this.platformBaseUrl = platformBaseUrl == null ? "" : platformBaseUrl.replaceAll("/+$", "");
        this.internalApiKey = internalApiKey == null ? "" : internalApiKey;
    }

    @Override
    public void reportUnhandledException(
            String serviceName,
            String traceId,
            String requestMethod,
            String requestPath,
            Throwable exception
    ) {
        if (platformBaseUrl.isBlank()) {
            return;
        }
        String exceptionClass = exception == null ? "UnknownException" : exception.getClass().getName();
        String message = exception == null || exception.getMessage() == null ? "" : exception.getMessage();
        String stackTrace = truncate(stackTraceOf(exception), 4000);
        String path = (requestMethod == null ? "" : requestMethod + " ") + (requestPath == null ? "" : requestPath);

        String payload = "{"
                + "\"serviceName\":" + jsonString(serviceName) + ","
                + "\"traceId\":" + jsonString(traceId) + ","
                + "\"requestPath\":" + jsonString(path.trim()) + ","
                + "\"exceptionClass\":" + jsonString(exceptionClass) + ","
                + "\"message\":" + jsonString(truncate(message, 1000)) + ","
                + "\"stackTrace\":" + jsonString(stackTrace)
                + "}";

        executor.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(platformBaseUrl + "/internal/v1/monitoring/errors"))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .header("X-Internal-Api-Key", internalApiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 400) {
                    log.debug("Remote error report returned HTTP {}", resp.statusCode());
                }
            } catch (Exception reportEx) {
                log.debug("Failed to send remote error report to platform-api: {}", reportEx.getMessage());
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

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "\n... [truncated]";
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
