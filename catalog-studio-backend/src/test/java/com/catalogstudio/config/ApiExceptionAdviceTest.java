package com.catalogstudio.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.catalogstudio.common.api.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;

class ApiExceptionAdviceTest {

    @Test
    void missingExtensionKeyIsABadRequest() throws Exception {
        MethodParameter parameter = new MethodParameter(
                SampleHandler.class.getDeclaredMethod("ping", String.class), 0);
        MissingRequestHeaderException ex = new MissingRequestHeaderException("X-Extension-Key", parameter);

        ResponseEntity<ApiResponse<Void>> response = new ApiExceptionAdvice().handleMissingHeader(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().message()).isEqualTo("Validation failed");
        assertThat(response.getBody().errors()).containsExactly(
                new ApiResponse.FieldError("X-Extension-Key", "Required header is missing"));
    }

    private static final class SampleHandler {
        @SuppressWarnings("unused")
        void ping(String key) {
            // signature fixture for MethodParameter
        }
    }
}
