package com.catalogstudio.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "catalogstudio")
public record CatalogStudioProperties(
        Jwt jwt,
        Cors cors,
        Storage storage,
        Ai ai,
        Upload upload,
        Security security,
        Seed seed,
        @DefaultValue Mail mail,
        @DefaultValue Otp otp,
        @DefaultValue Google google,
        @DefaultValue Billing billing,
        @DefaultValue Tingily tingily,
        @DefaultValue Whatsapp whatsapp,
        @DefaultValue Sms sms,
        @DefaultValue MeeshoPanel meeshoPanel,
        @DefaultValue Oms oms,
        @DefaultValue Wholesale wholesale,
        @DefaultValue CloudCost cloudCost,
        @DefaultValue Modules modules
) {
    public record Jwt(String secret, long accessTokenMinutes, long refreshTokenDays) {}

    public record Cors(List<String> allowedOrigins) {
        public String publicAppOrigin() {
            if (allowedOrigins != null) {
                String www = null;
                String apex = null;
                String local = null;
                for (String raw : allowedOrigins) {
                    if (raw == null || raw.isBlank()) {
                        continue;
                    }
                    String origin = raw.trim().replaceAll("/+$", "");
                    if (origin.contains("*")) {
                        continue;
                    }
                    String lower = origin.toLowerCase();
                    // Prefer www so Cashfree return_url matches the host sellers actually use
                    // (localStorage auth is origin-scoped; apex vs www must not diverge).
                    if (lower.startsWith("https://www.catalogstudio.in")) {
                        www = origin;
                    } else if (lower.startsWith("https://catalogstudio.in") && apex == null) {
                        apex = origin;
                    } else if (local == null && (lower.contains("localhost") || lower.contains("127.0.0.1"))) {
                        local = origin;
                    }
                }
                if (www != null) {
                    return www;
                }
                if (apex != null) {
                    return apex;
                }
                if (local != null) {
                    return local;
                }
                for (String raw : allowedOrigins) {
                    if (raw != null && !raw.isBlank() && !raw.contains("*")) {
                        return raw.trim().replaceAll("/+$", "");
                    }
                }
            }
            return "https://www.catalogstudio.in";
        }

        /** True when origin is an allowed app origin (scheme + host), used to trust Cashfree return URLs. */
        public boolean isAllowedAppOrigin(String candidate) {
            if (candidate == null || candidate.isBlank()) {
                return false;
            }
            String normalized = candidate.trim().replaceAll("/+$", "");
            if (allowedOrigins == null) {
                return false;
            }
            for (String raw : allowedOrigins) {
                if (raw == null || raw.isBlank() || raw.contains("*")) {
                    continue;
                }
                if (normalized.equalsIgnoreCase(raw.trim().replaceAll("/+$", ""))) {
                    return true;
                }
            }
            return false;
        }
    }

    public record Storage(String provider, String localPath, String publicBaseUrl) {}

    public record Ai(
            String provider,
            String apiKey,
            String model,
            int timeoutSeconds,
            String promptPath,
            @DefaultValue("gpt-image-1") String imageModel,
            /** OpenAI images quality: low | medium | high | auto */
            @DefaultValue("medium") String imageQuality,
            /** OpenAI edits input_fidelity for gpt-image models: low | high */
            @DefaultValue("high") String imageInputFidelity
    ) {}

    public record Upload(int maxImages, long maxFileBytes, List<String> allowedContentTypes) {}

    public record Security(int rateLimitPerMinute, int authRateLimitPerMinute) {}

    public record Seed(String adminEmail, String adminPassword, String demoSellerEmail, String demoSellerPassword) {}

    public record Mail(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("zoho") String provider,
            @DefaultValue("smtp.zoho.in") String host,
            @DefaultValue("587") int port,
            String username,
            String password,
            String from,
            @DefaultValue("Catalog Studio") String fromName,
            @DefaultValue("true") boolean startTls,
            @DefaultValue("https://api.zeptomail.in/v1.1/email") String zeptomailApiUrl,
            String zeptomailSendToken,
            @DefaultValue("") String supportInbox
    ) {
        public String fromAddress() {
            if (from != null && !from.isBlank()) {
                return from;
            }
            return username;
        }

        public boolean smtpProvider() {
            String value = provider == null ? "" : provider.trim();
            return value.equalsIgnoreCase("zoho")
                    || value.equalsIgnoreCase("smtp")
                    || value.equalsIgnoreCase("gmail");
        }

        public boolean smtpReady() {
            return smtpProvider()
                    && username != null && !username.isBlank()
                    && password != null && !password.isBlank();
        }

        public String smtpFromAddress() {
            if (smtpProvider() && username != null && !username.isBlank()) {
                return username.trim();
            }
            String address = fromAddress();
            if (address != null && !address.isBlank()) {
                return address.trim();
            }
            return username == null ? null : username.trim();
        }

        public String resolvedHost() {
            String configured = host == null || host.isBlank() ? "smtp.zoho.in" : host.trim();
            if (gmailMailbox() && configured.toLowerCase().contains("zoho")) {
                return "smtp.gmail.com";
            }
            return configured;
        }

        public boolean gmailMailbox() {
            return endsWithGmail(username) || endsWithGmail(smtpFromAddress());
        }

        public String maskedUsername() {
            if (username == null || username.isBlank()) {
                return "(empty)";
            }
            String value = username.trim();
            int at = value.indexOf('@');
            if (at <= 1) {
                return "***";
            }
            return value.charAt(0) + "***" + value.substring(at);
        }

        private static boolean endsWithGmail(String value) {
            return value != null && value.trim().toLowerCase().endsWith("@gmail.com");
        }
    }

    public record Otp(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("6") int length,
            @DefaultValue("10") int ttlMinutes,
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("60") int resendSeconds,
            @DefaultValue("false") boolean logCode
    ) {}

    public record Google(
            @DefaultValue("") String mapsApiKey,
            @DefaultValue("") String oauthClientId
    ) {
        public boolean oauthEnabled() {
            return oauthClientId != null && !oauthClientId.isBlank();
        }
    }

    public record Billing(@DefaultValue("919560111849") String whatsappNumber) {
        public String resolvedWhatsappNumber() {
            String cleaned = whatsappNumber == null ? "" : whatsappNumber.replaceAll("[^0-9]", "");
            if (cleaned.startsWith("00")) {
                cleaned = cleaned.substring(2);
            }
            if (cleaned.length() == 10) {
                return "91" + cleaned;
            }
            return cleaned;
        }
    }

    /** Meesho trending via Tingily Pro account credentials. */
    public record Tingily(
            @DefaultValue("https://engine1.tingily.com") String baseUrl,
            @DefaultValue("") String email,
            @DefaultValue("") String password,
            @DefaultValue("") String token,
            @DefaultValue("40") int fetchLimit
    ) {}

    /**
     * Optional outbound WhatsApp API. When disabled, campaign WhatsApp items are skipped
     * (templates still live in DB). Users may have mobile numbers, but send requires a provider.
     *
     * <p>{@code provider}: {@code meta} (Cloud API), {@code zoho} (CPaaS), or {@code bearer} (generic).
     * For Meta, {@code fromNumber} is the WhatsApp <em>phone number id</em> (not E.164), and
     * {@code templateLanguage} is the Meta template language code (e.g. {@code en}).
     */
    public record Whatsapp(
            @DefaultValue("false") boolean sendEnabled,
            @DefaultValue("meta") String provider,
            @DefaultValue("https://graph.facebook.com/v21.0") String apiUrl,
            @DefaultValue("") String apiToken,
            @DefaultValue("") String fromNumber,
            @DefaultValue("") String templateAlias,
            @DefaultValue("") String templateKey,
            @DefaultValue("body") String mergeBodyField,
            @DefaultValue("en") String templateLanguage,
            /**
             * Meta Authentication / utility template for OTP (body {{1}} = code).
             * When blank, OTP WhatsApp is treated as pending approval.
             */
            @DefaultValue("") String otpTemplateAlias,
            @DefaultValue("en") String otpTemplateLanguage,
            /**
             * Marketing template with IMAGE header + URL button (1 product image).
             * Created as {@code catalog_studio_promo_media}.
             */
            @DefaultValue("catalog_studio_promo_media") String promoMediaTemplateAlias,
            /**
             * Marketing carousel with exactly 5 IMAGE cards + URL buttons.
             * Created as {@code catalog_studio_promo_carousel5}. Meta requires fixed card count.
             */
            @DefaultValue("catalog_studio_promo_carousel5") String promoCarouselTemplateAlias
    ) {}

    /**
     * Optional outbound SMS. {@code provider}: {@code msg91} (Flow or DLT v2) or {@code zoho} (CPaaS).
     * India DLT requires a registered 6-char sender ({@code senderKey}) + approved template id.
     * When {@code peId} is set and {@code templateKey} is a numeric DLT Template ID, MSG91 uses
     * the v2 sendsms API with {@code DLT_TE_ID}/{@code PE_ID}. Otherwise Flow API is used.
     */
    public record Sms(
            @DefaultValue("false") boolean sendEnabled,
            @DefaultValue("msg91") String provider,
            @DefaultValue("https://control.msg91.com/api/v5/flow") String apiUrl,
            @DefaultValue("") String apiToken,
            @DefaultValue("") String senderKey,
            @DefaultValue("") String templateAlias,
            @DefaultValue("") String templateKey,
            /** DLT TE id for content-only SMS (falls back to templateKey). */
            @DefaultValue("") String templateKeyContent,
            /** DLT TE id for content + URL SMS (falls back to templateKey). */
            @DefaultValue("") String templateKeyLink,
            /** DLT TE id for content + Call {number} SMS (falls back to templateKey). */
            @DefaultValue("") String templateKeyPhone,
            /** DLT TE id for content + URL + Call {number} SMS (falls back to link/templateKey). */
            @DefaultValue("") String templateKeyBoth,
            @DefaultValue("body") String mergeBodyField,
            @DefaultValue("") String peId,
            @DefaultValue("") String contentPrefix,
            /**
             * DLT body after content-prefix. Use {@code {greeting}} and {@code {product}}.
             * Must match the approved TrueConnect/MSG91 template exactly.
             */
            @DefaultValue("Hello {greeting}, new wholesale {product} deals are live today. Check your catalogue for rates. Reply STOP to opt out.")
            String contentBodyTemplate,
            /**
             * DLT link body after content-prefix. Use {@code {greeting}}, {@code {product}}, and {@code {url}}.
             * Must match the approved TrueConnect/MSG91 template exactly.
             */
            @DefaultValue("Hello {greeting}, new wholesale {product} deals are live today. View the catalogue at {url} Reply STOP to opt out.")
            String linkBodyTemplate,
            /**
             * DLT TE id for transactional OTP SMS. When blank, OTP SMS is pending approval.
             * Register Exact body with TrueConnect / MSG91, then set env — no code change needed.
             */
            @DefaultValue("") String templateKeyOtp,
            /**
             * Must match the approved OTP DLT template. Placeholders: {@code {otp}}, {@code {minutes}}.
             */
            @DefaultValue("Your Catalog Studio verification code is {otp}. Valid for {minutes} minutes. Do not share with anyone.")
            String otpBodyTemplate
    ) {}

    /** Wholesale marketplace (Live Stock) settings. */
    public record Wholesale(@DefaultValue Gst gst) {
        /**
         * GST verification.
         * <ul>
         *   <li>{@code mock} — local/dev (format only)</li>
         *   <li>{@code gstinapi} — gstinapi.in (recommended for prod)</li>
         *   <li>{@code http} — generic GET/POST registry API</li>
         * </ul>
         */
        public record Gst(
                @DefaultValue("mock") String provider,
                @DefaultValue("") String httpUrl,
                @DefaultValue("") String httpApiKey,
                @DefaultValue("0.72") double nameMatchThreshold,
                @DefaultValue("https://www.gstinapi.in") String gstinapiBaseUrl,
                @DefaultValue("") String gstinapiApiKey
        ) {
            public String providerKey() {
                return provider == null ? "mock" : provider.trim().toLowerCase();
            }

            public boolean mockProvider() {
                return "mock".equals(providerKey()) || providerKey().isBlank();
            }

            public boolean gstinapiProvider() {
                return "gstinapi".equals(providerKey());
            }

            public boolean httpProvider() {
                return "http".equals(providerKey());
            }

            public boolean liveProvider() {
                return gstinapiProvider() || httpProvider();
            }

            public boolean gstinapiConfigured() {
                return notBlank(gstinapiApiKey);
            }

            public String gstinapiLookupUrl(String gstin) {
                String base = notBlank(gstinapiBaseUrl)
                        ? gstinapiBaseUrl.trim().replaceAll("/+$", "")
                        : "https://www.gstinapi.in";
                return base + "/v1/gstin/" + gstin;
            }

            private static boolean notBlank(String value) {
                return value != null && !value.isBlank();
            }
        }
    }

    /** Meesho Supplier Panel OMS connector (email/password, Base-style). */
    public record MeeshoPanel(
            @DefaultValue("https://supplier.meesho.com") String baseUrl,
            /** When true, connect fails unless Meesho login probe verifies. */
            @DefaultValue("false") boolean liveAuthRequired
    ) {}

    /**
     * Platform OMS credentials (Base.com-style). Prefer env / property file — not UI paste.
     * Super admin triggers sync; secrets stay in .env / .env.gcp.
     */
    public record Oms(
            @DefaultValue Flipkart flipkart,
            @DefaultValue Amazon amazon,
            @DefaultValue Meesho meesho,
            @DefaultValue Myntra myntra
    ) {
        public record Flipkart(
                @DefaultValue("false") boolean enabled,
                @DefaultValue("") String appId,
                @DefaultValue("") String appSecret,
                @DefaultValue("") String locationId
        ) {
            public boolean configured() {
                return notBlank(appId) && notBlank(appSecret);
            }
        }

        public record Amazon(
                @DefaultValue("false") boolean enabled,
                @DefaultValue("") String clientId,
                @DefaultValue("") String clientSecret,
                @DefaultValue("") String refreshToken,
                @DefaultValue("A21TJRUUN4KGV") String marketplaceId,
                /** Selling Partner ID (Seller Central → Account Info). Required for Listings Items path. */
                @DefaultValue("") String sellerId,
                @DefaultValue("true") boolean sandbox,
                /** SP-API application id (amzn1.sp.solution....) used for Seller Central consent. */
                @DefaultValue("") String applicationId,
                @DefaultValue("https://www.catalogstudio.in/api/v1/marketplaces/amazon/callback") String redirectUri,
                @DefaultValue("https://sellercentral.amazon.in") String consentBaseUrl,
                /** When true, consent URI includes version=beta (required while app is Draft). */
                @DefaultValue("true") boolean draft
        ) {
            public boolean configured() {
                return notBlank(clientId) && notBlank(clientSecret) && notBlank(refreshToken);
            }

            /** Platform LWA app ready for multi-seller OAuth (refresh token is per seller). */
            public boolean oauthReady() {
                return enabled
                        && notBlank(clientId)
                        && notBlank(clientSecret)
                        && notBlank(applicationId)
                        && notBlank(redirectUri);
            }
        }

        public record Meesho(
                @DefaultValue("false") boolean enabled,
                @DefaultValue("") String email,
                @DefaultValue("") String password,
                @DefaultValue("https://supplier.meesho.com") String baseUrl,
                @DefaultValue("false") boolean liveAuthRequired,
                /**
                 * When false (default, Base.com multi-seller): each user must connect their own
                 * Meesho panel login; inventory/orders stay isolated per user.
                 * When true: single-shop mode using MEESHO_PANEL_EMAIL/PASSWORD from the property file.
                 */
                @DefaultValue("false") boolean preferPropertyCredentials,
                /** Poll Meesho orders on a schedule (Base ~5 min). */
                @DefaultValue("true") boolean autoSyncEnabled,
                @DefaultValue("300000") long orderPollMs,
                /** Push stock to Meesho whenever CS inventory changes. */
                @DefaultValue("true") boolean pushStockOnChange,
                /** Reserve warehouse stock when a Meesho order is imported. */
                @DefaultValue("true") boolean reserveOnOrderImport,
                /**
                 * Base-style browser login worker (Playwright). Empty = disabled.
                 * Example: http://meesho-browser-worker:8091
                 */
                @DefaultValue("http://meesho-browser-worker:8091") String browserWorkerUrl
        ) {
            public boolean configured() {
                return notBlank(email) && notBlank(password);
            }

            public boolean browserWorkerConfigured() {
                return notBlank(browserWorkerUrl);
            }
        }

        /**
         * Myntra PPMP partner API (MMIP). Not open self-serve — merchant id + secret issued after
         * seller/OMS integration ticket. Multi-seller SaaS typically stores per-seller secrets.
         */
        public record Myntra(
                @DefaultValue("false") boolean enabled,
                @DefaultValue("") String merchantId,
                @DefaultValue("") String secretKey,
                @DefaultValue("") String warehouseId,
                @DefaultValue("https://apis.myntra.com") String baseUrl
        ) {
            public boolean configured() {
                return notBlank(merchantId) && notBlank(secretKey);
            }
        }

        private static boolean notBlank(String value) {
            return value != null && !value.isBlank();
        }
    }

    /**
     * GCP cloud cost dashboard (superadmin). Uses Billing Budgets API + optional BigQuery export.
     */
    public record CloudCost(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("012AA3-8490F8-BDB5E6") String billingAccountId,
            @DefaultValue("INR") String currencyCode,
            @DefaultValue("30000") long annualBudgetInr,
            @DefaultValue("catalog-studio-prod") String quotaProjectId,
            @DefaultValue BigQueryExport bigQuery,
            List<TrackedProject> projects
    ) {
        public record BigQueryExport(
                @DefaultValue("true") boolean enabled,
                @DefaultValue("catalog-studio-prod") String projectId,
                @DefaultValue("gcp_billing_export") String datasetId,
                /** Empty = auto-discover gcp_billing_export_v1_* table. */
                @DefaultValue("") String tableId
        ) {}

        public record TrackedProject(
                String id,
                String name,
                @DefaultValue("") String note
        ) {}
    }

    /**
     * Feature flags for strangler-fig extraction.
     * wholesaleEnabled must stay false: supplier-service owns /api/v1/wholesale/**
     * and platform no longer ships the wholesale module.
     */
    public record Modules(
            @DefaultValue("false") boolean wholesaleEnabled,
            @DefaultValue("catalog-studio-internal") String internalApiKey
    ) {}
}
