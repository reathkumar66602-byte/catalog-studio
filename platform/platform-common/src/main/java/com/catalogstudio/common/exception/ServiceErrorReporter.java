package com.catalogstudio.common.exception;

/**
 * Optional hook implemented by services to report unhandled 5xx exceptions
 * to the central monitoring & alerting pipeline.
 */
public interface ServiceErrorReporter {

    void reportUnhandledException(
            String serviceName,
            String traceId,
            String requestMethod,
            String requestPath,
            Throwable exception
    );
}
