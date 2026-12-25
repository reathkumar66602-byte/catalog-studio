package com.catalogstudio.config;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.monitoring.service.PlatformServiceErrorReporter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps API and bean-validation failures to {@link ApiResponse} without going through
 * {@code sendError(/error)}, which Spring Security was turning into a generic 401 Unauthorized.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class ApiExceptionAdvice {

    @Autowired(required = false)
    private PlatformServiceErrorReporter errorReporter;

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handle(ApiException ex) {
        ApiResponse<Void> body = ex.getCode() != null && !ex.getCode().isBlank()
                ? ApiResponse.errorCoded(ex.getMessage(), ex.getCode())
                : ApiResponse.error(ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        List<ApiResponse.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionAdvice::toFieldError)
                .toList();
        return ResponseEntity.badRequest().body(ApiResponse.validation(primaryMessage(errors), errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraint(ConstraintViolationException ex) {
        List<ApiResponse.FieldError> errors = ex.getConstraintViolations().stream()
                .map(v -> new ApiResponse.FieldError(
                        v.getPropertyPath() == null ? null : v.getPropertyPath().toString(),
                        v.getMessage() == null || v.getMessage().isBlank() ? "Invalid value" : v.getMessage()))
                .toList();
        return ResponseEntity.badRequest().body(ApiResponse.validation(primaryMessage(errors), errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("Request body is invalid or incomplete"));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingHeader(MissingRequestHeaderException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.validation(
                "Validation failed",
                List.of(new ApiResponse.FieldError(ex.getHeaderName(), "Required header is missing"))));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnknown(Exception ex, HttpServletRequest request) {
        String traceId = UUID.randomUUID().toString();
        String path = request == null ? "" : request.getRequestURI();
        String method = request == null ? "" : request.getMethod();
        log.error("Unhandled error traceId={} path={}", traceId, path, ex);
        if (errorReporter != null) {
            errorReporter.reportUnhandledException(traceId, method, path, ex);
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("We could not complete this request. Please try again.", traceId));
    }

    private static ApiResponse.FieldError toFieldError(FieldError fieldError) {
        String message = fieldError.getDefaultMessage();
        if (message == null || message.isBlank()) {
            message = "Invalid value";
        }
        return new ApiResponse.FieldError(fieldError.getField(), message);
    }

    private static String primaryMessage(List<ApiResponse.FieldError> errors) {
        if (errors == null || errors.isEmpty()) {
            return "Validation failed";
        }
        return errors.get(0).message();
    }
}
