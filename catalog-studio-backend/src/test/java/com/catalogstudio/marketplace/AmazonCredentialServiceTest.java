package com.catalogstudio.marketplace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.marketplace.crypto.CredentialCrypto;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceConnection.ConnectionStatus;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.marketplace.service.AmazonCredentialService;
import com.catalogstudio.marketplace.service.AmazonSpApiConnectionService;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AmazonCredentialServiceTest {

    @Mock MarketplaceConnectionRepository connectionRepository;

    CredentialCrypto crypto;
    AmazonCredentialService service;
    CatalogStudioProperties properties;

    @BeforeEach
    void setUp() {
        properties = props(false, "", "", "", true);
        crypto = new CredentialCrypto(properties);
        service = new AmazonCredentialService(properties, connectionRepository, crypto);
    }

    @Test
    void resolvePrefersConnectionOverEmptyEnv() {
        Map<String, Object> cfg = new HashMap<>();
        cfg.put("clientId", "amzn1.application-oa2-client.abcdef12");
        cfg.put("clientSecretEnc", crypto.encrypt("amzn1.oa2-cs.v1.supersecretvalue"));
        cfg.put("refreshTokenEnc", crypto.encrypt("Atzr|IwEBIExampleRefreshTokenValue1234567890"));
        cfg.put("marketplaceId", "A21TJRUUN4KGV");
        cfg.put("sellerId", "A1SELLER");
        cfg.put("sandbox", true);
        cfg.put("syncEnabled", true);

        MarketplaceConnection connection = MarketplaceConnection.builder()
                .marketplace(AmazonSpApiConnectionService.MARKETPLACE)
                .connectionType(AmazonSpApiConnectionService.TYPE_SP_API)
                .status(ConnectionStatus.CONNECTED)
                .configurationJson(cfg)
                .build();
        when(connectionRepository.findByUserIdAndMarketplace(9L, "AMAZON")).thenReturn(Optional.of(connection));

        var resolved = service.resolve(9L);
        assertThat(resolved.source()).isEqualTo("CONNECTION_DB");
        assertThat(resolved.clientId()).startsWith("amzn1.application");
        assertThat(resolved.sellerId()).isEqualTo("A1SELLER");
        assertThat(resolved.sandbox()).isTrue();
        assertThat(service.canResolve(9L)).isTrue();
    }

    @Test
    void resolveFallsBackToPropertyFile() {
        properties = props(
                true,
                "amzn1.application-oa2-client.envclient",
                "amzn1.oa2-cs.v1.envsecretvalue",
                "Atzr|EnvRefreshTokenValue123456789012",
                false);
        crypto = new CredentialCrypto(properties);
        service = new AmazonCredentialService(properties, connectionRepository, crypto);
        when(connectionRepository.findByUserIdAndMarketplace(3L, "AMAZON")).thenReturn(Optional.empty());

        var resolved = service.resolve(3L);
        assertThat(resolved.source()).isEqualTo("PROPERTY_FILE");
        assertThat(resolved.clientId()).contains("envclient");
        assertThat(resolved.sandbox()).isFalse();
    }

    @Test
    void resolveThrowsWhenNeitherConnectionNorEnv() {
        when(connectionRepository.findByUserIdAndMarketplace(2L, "AMAZON")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resolve(2L)).isInstanceOf(ApiException.class);
        assertThat(service.canResolve(2L)).isFalse();
    }

    private static CatalogStudioProperties props(
            boolean enabled, String clientId, String secret, String refresh, boolean sandbox) {
        return new CatalogStudioProperties(
                new CatalogStudioProperties.Jwt("secret-secret-secret-secret-secret-12", 15, 7),
                new CatalogStudioProperties.Cors(java.util.List.of("http://localhost:5173")),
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
                        new CatalogStudioProperties.Oms.Amazon(enabled, clientId, secret, refresh, "A21TJRUUN4KGV", "", sandbox, "", "https://www.catalogstudio.in/api/v1/marketplaces/amazon/callback", "https://sellercentral.amazon.in", true),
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
    }
}
