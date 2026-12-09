package com.catalogstudio.config;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Fail fast in production when critical secrets are missing or still at known defaults. */
@Slf4j
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProdSecretsValidator {

    private static final String DEFAULT_INTERNAL = "catalog-studio-internal";
    private static final String DEFAULT_JWT_MARKER = "dev-only";

    private final CatalogStudioProperties properties;
    private final Environment environment;

    @PostConstruct
    void validate() {
        String jwt = properties.jwt().secret();
        String internal = properties.modules().internalApiKey();
        StringBuilder errors = new StringBuilder();

        if (!StringUtils.hasText(jwt) || jwt.length() < 32) {
            errors.append("JWT_SECRET must be set and at least 32 characters. ");
        } else if (jwt.toLowerCase(Locale.ROOT).contains(DEFAULT_JWT_MARKER)
                || jwt.toLowerCase(Locale.ROOT).contains("change-this")) {
            errors.append("JWT_SECRET must not use the development default. ");
        }

        if (!StringUtils.hasText(internal) || DEFAULT_INTERNAL.equals(internal.trim())) {
            errors.append("INTERNAL_API_KEY must be set to a non-default value. ");
        }

        String active = String.join(",", environment.getActiveProfiles());
        if (errors.length() > 0) {
            throw new IllegalStateException(
                    "Refusing to start Catalog Studio in prod (" + active + "): " + errors
                            + "Check .env.gcp / secrets before deploy.");
        }
        log.info(
                "Prod secrets validated (jwtBytes={}, internalKeyPresent={})",
                jwt.getBytes(StandardCharsets.UTF_8).length,
                StringUtils.hasText(internal));
    }
}
