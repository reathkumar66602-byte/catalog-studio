package com.catalogstudio.common.secretmgr;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optional GCP Secret Manager loader. Disabled unless {@code GCP_SECRET_MANAGER_ENABLED=true}.
 * Existing environment variables always win, so a live VM that still uses {@code .env.gcp}
 * keeps booting if Secret Manager is off, unreachable, or not yet populated.
 * Secret values are never logged.
 */
public final class SecretManagerBootstrap {

    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"access_token\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SECRET_DATA = Pattern.compile("\"data\"\\s*:\\s*\"([^\"]+)\"");

    private static final Map<String, String> DEFAULT_SECRETS = new LinkedHashMap<>();

    static {
        DEFAULT_SECRETS.put("JWT_SECRET", "jwt-secret");
        DEFAULT_SECRETS.put("DATA_ENCRYPTION_KEY", "data-encryption-key");
        DEFAULT_SECRETS.put("DATABASE_PASSWORD", "database-password");
        DEFAULT_SECRETS.put("INTERNAL_API_KEY", "internal-api-key");
        DEFAULT_SECRETS.put("AI_API_KEY", "ai-api-key");
        DEFAULT_SECRETS.put("SUPPORT_AI_API_KEY", "support-ai-api-key");
        DEFAULT_SECRETS.put("ZEPTOMAIL_SEND_TOKEN", "zeptomail-send-token");
        DEFAULT_SECRETS.put("ZOHO_MAIL_PASSWORD", "zoho-mail-password");
        DEFAULT_SECRETS.put("GSTINAPI_API_KEY", "gstinapi-api-key");
        DEFAULT_SECRETS.put("RABBITMQ_PASSWORD", "rabbitmq-password");
        DEFAULT_SECRETS.put("REDIS_PASSWORD", "redis-password");
    }

    private SecretManagerBootstrap() {}

    public static void loadIfEnabled() {
        if (!enabled()) {
            return;
        }
        String project = firstNonBlank(System.getenv("GCP_PROJECT_ID"), System.getProperty("GCP_PROJECT_ID"));
        if (project == null) {
            System.err.println("Secret Manager enabled but GCP_PROJECT_ID is missing; using environment secrets.");
            return;
        }
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            String token = metadataToken(client);
            if (token == null) {
                System.err.println("Secret Manager token unavailable; using environment secrets.");
                return;
            }
            String prefix = firstNonBlank(System.getenv("GCP_SECRET_PREFIX"), System.getProperty("GCP_SECRET_PREFIX"), "catalog-studio-");
            int loaded = 0;
            for (Map.Entry<String, String> entry : DEFAULT_SECRETS.entrySet()) {
                if (alreadySet(entry.getKey())) {
                    continue;
                }
                String value = accessSecret(client, token, project, prefix + entry.getValue());
                if (value != null && !value.isBlank()) {
                    System.setProperty(entry.getKey(), value);
                    loaded++;
                }
            }
            System.out.println("Secret Manager loaded " + loaded + " missing credential(s); existing env values were kept.");
        } catch (Exception ex) {
            System.err.println("Secret Manager load skipped; using environment secrets.");
        }
    }

    private static boolean enabled() {
        String flag = firstNonBlank(System.getenv("GCP_SECRET_MANAGER_ENABLED"), System.getProperty("GCP_SECRET_MANAGER_ENABLED"));
        return flag != null && ("true".equalsIgnoreCase(flag) || "1".equals(flag));
    }

    private static boolean alreadySet(String key) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) {
            return true;
        }
        String prop = System.getProperty(key);
        return prop != null && !prop.isBlank();
    }

    private static String metadataToken(HttpClient client) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token"))
                .timeout(Duration.ofSeconds(3))
                .header("Metadata-Flavor", "Google")
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || response.body() == null) {
            return null;
        }
        Matcher matcher = ACCESS_TOKEN.matcher(response.body());
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String accessSecret(HttpClient client, String token, String project, String secretId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://secretmanager.googleapis.com/v1/projects/"
                            + project + "/secrets/" + secretId + "/versions/latest:access"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + token)
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200 || response.body() == null) {
                return null;
            }
            Matcher matcher = SECRET_DATA.matcher(response.body());
            if (!matcher.find()) {
                return null;
            }
            return new String(Base64.getDecoder().decode(matcher.group(1)), StandardCharsets.UTF_8).trim();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
