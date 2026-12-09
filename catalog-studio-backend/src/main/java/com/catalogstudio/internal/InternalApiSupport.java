package com.catalogstudio.internal;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class InternalApiSupport {

    public static final String HEADER = "X-Internal-Api-Key";

    private final CatalogStudioProperties properties;

    public void requireInternalKey(HttpServletRequest request) {
        String expected = properties.modules().internalApiKey();
        String provided = request.getHeader(HEADER);
        if (!StringUtils.hasText(expected) || !StringUtils.hasText(provided) || !constantTimeEquals(expected, provided)) {
            throw ApiException.unauthorized("Invalid internal API key");
        }
    }

    static boolean constantTimeEquals(String expected, String provided) {
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = provided.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }
}
