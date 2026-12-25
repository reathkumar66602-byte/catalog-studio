package com.catalogstudio.security;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private volatile long lastCleanupEpoch;

    public RateLimitFilter(CatalogStudioProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/v1/campaign-content/")) {
            filterChain.doFilter(request, response);
            return;
        }
        boolean strictAuth = path.startsWith("/api/v1/auth/")
                && !path.equals("/api/v1/auth/providers")
                && !path.equals("/api/v1/auth/logout")
                && !path.equals("/api/v1/auth/refresh-token");
        int limit = strictAuth
                ? Math.max(40, properties.security().authRateLimitPerMinute())
                : properties.security().rateLimitPerMinute();
        String key = clientIp(request) + ":" + (strictAuth ? "auth" : "api");
        if (!allow(key, limit)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), ApiResponse.error("Too many requests. Please try again shortly."));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean allow(String key, int limit) {
        long now = Instant.now().getEpochSecond();
        maybeCleanup(now);
        Window window = windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.startEpoch >= 60) {
                return new Window(now, 1);
            }
            existing.count++;
            return existing;
        });
        return window.count <= limit;
    }

    private void maybeCleanup(long now) {
        if (now - lastCleanupEpoch < 120) {
            return;
        }
        lastCleanupEpoch = now;
        Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Window> entry = it.next();
            if (now - entry.getValue().startEpoch >= 120) {
                it.remove();
            }
        }
    }

    /** Prefer reverse-proxy client IP when present (nginx / gateway). */
    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",")[0].trim();
            if (StringUtils.hasText(first)) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private static final class Window {
        private final long startEpoch;
        private int count;

        private Window(long startEpoch, int count) {
            this.startEpoch = startEpoch;
            this.count = count;
        }
    }
}
