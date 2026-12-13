package com.catalogstudio.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.marketplace.service.AmazonOAuthService;
import com.catalogstudio.marketplace.service.AmazonSpApiConnectionService;
import com.catalogstudio.security.JwtService;
import com.catalogstudio.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AmazonOAuthServiceTest {

    @Mock MarketplaceConnectionRepository connectionRepository;
    @Mock UserRepository userRepository;
    @Mock AmazonSpApiConnectionService connectionService;

    CatalogStudioProperties properties;
    JwtService jwtService;
    AmazonOAuthService service;

    @BeforeEach
    void setUp() {
        properties = new CatalogStudioProperties(
                new CatalogStudioProperties.Jwt("secret-secret-secret-secret-secret-12", 15, 7),
                new CatalogStudioProperties.Cors(java.util.List.of("https://www.catalogstudio.in")),
                new CatalogStudioProperties.Storage("local", "./uploads", "http://localhost"),
                new CatalogStudioProperties.Ai("mock", "", "mock", 30, "classpath:x", "gpt-image-1", "high", "high"),
                new CatalogStudioProperties.Upload(5, 1, java.util.List.of("image/jpeg")),
                new CatalogStudioProperties.Security(60, 10),
                new CatalogStudioProperties.Seed("a", "b", "c", "d"),
                new CatalogStudioProperties.Mail(false, "zoho", "h", 587, "", "", "", "CS", true, "", "", ""),
                new CatalogStudioProperties.Otp(false, 6, 10, 5, 60, false),
                new CatalogStudioProperties.Google("", ""),
                new CatalogStudioProperties.Billing("91"),
                new CatalogStudioProperties.Tingily("https://x", "", "", "", 40),
                new CatalogStudioProperties.Whatsapp(false, "meta", "", "", "", "", "", "body", "en"),
                new CatalogStudioProperties.Sms(false, "zoho", "https://cpaas.zoho.in/v1.1/sms", "", "", "", "", "", "", "", "", "body", "", "", "tpl", "link"),
                new CatalogStudioProperties.MeeshoPanel("https://supplier.meesho.com", false),
                new CatalogStudioProperties.Oms(
                        new CatalogStudioProperties.Oms.Flipkart(false, "", "", ""),
                        new CatalogStudioProperties.Oms.Amazon(
                                true,
                                "amzn1.application-oa2-client.abc12345",
                                "amzn1.oa2-cs.v1.supersecretvalue",
                                "",
                                "A21TJRUUN4KGV",
                                "",
                                false,
                                "amzn1.sp.solution.c16df3ac-116e-4710-8187-20c5a7c603e0",
                                "https://www.catalogstudio.in/api/v1/marketplaces/amazon/callback",
                                "https://sellercentral.amazon.in",
                                true),
                        new CatalogStudioProperties.Oms.Meesho(
                                false, "", "", "https://supplier.meesho.com", false, true, true, 300000L, true, true, "http://meesho-browser-worker:8091"),
                        new CatalogStudioProperties.Oms.Myntra(false, "", "", "", "https://apis.myntra.com")),
                new CatalogStudioProperties.Wholesale(new CatalogStudioProperties.Wholesale.Gst(
                        "mock", "", "", 0.72, "https://www.gstinapi.in", "")),
                new CatalogStudioProperties.CloudCost(
                        true,
                        "012AA3-8490F8-BDB5E6",
                        "INR",
                        30000,
                        "catalog-studio-prod",
                        new CatalogStudioProperties.CloudCost.BigQueryExport(
                                true, "catalog-studio-prod", "gcp_billing_export", ""),
                        java.util.List.of()),
                new CatalogStudioProperties.Modules(true, "catalog-studio-internal"));
        jwtService = new JwtService(properties);
        service = new AmazonOAuthService(
                properties,
                jwtService,
                connectionRepository,
                userRepository,
                new CredentialCrypto(properties),
                new ObjectMapper(),
                connectionService);
    }

    @Test
    void startBuildsIndiaConsentUrlWithDraftBeta() {
        var response = service.start(42L);
        assertThat(response.oauthReady()).isTrue();
        assertThat(response.authorizeUrl())
                .startsWith("https://sellercentral.amazon.in/apps/authorize/consent?")
                .contains("application_id=amzn1.sp.solution.c16df3ac-116e-4710-8187-20c5a7c603e0")
                .contains("version=beta")
                .contains("redirect_uri=")
                .contains("state=");
        long userId = jwtService.requireAmazonOAuthUserId(
                java.net.URLDecoder.decode(
                        response.authorizeUrl().replaceAll(".*[?&]state=([^&]+).*", "$1"),
                        java.nio.charset.StandardCharsets.UTF_8));
        assertThat(userId).isEqualTo(42L);
    }

    @Test
    void continueBuildsTrustedAmazonConfirmUrl() {
        var response = service.continueFromLoginUri(
                7L,
                new com.catalogstudio.marketplace.dto.AmazonOAuthContinueRequest(
                        "https://sellercentral.amazon.in/apps/authorize/confirm/amzn1.sp.solution.c16df3ac-116e-4710-8187-20c5a7c603e0",
                        "amazon-state-1",
                        "A1SELLER",
                        "beta"));
        assertThat(response.confirmUrl())
                .contains("amazon_state=amazon-state-1")
                .contains("version=beta")
                .contains("redirect_uri=")
                .contains("state=");
    }

    @Test
    void handleCallbackRejectsBadState() {
        String redirect = service.handleCallback("not-a-jwt", "A1", "code");
        assertThat(redirect).contains("amazon=error").contains("invalid_state");
    }
}
