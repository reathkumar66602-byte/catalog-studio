package com.catalogstudio.storage;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class LocalStorageServiceTest {

    private final LocalStorageService storage = new LocalStorageService(new CatalogStudioProperties(
            new CatalogStudioProperties.Jwt("secret-secret-secret-secret-secret-12", 15, 7),
            new CatalogStudioProperties.Cors(List.of("http://localhost:5173")),
            new CatalogStudioProperties.Storage("local", "./target/test-uploads", "http://localhost:8080/api/v1/files"),
            new CatalogStudioProperties.Ai("mock", "", "mock", 30, "classpath:prompts/product-analysis.txt", "gpt-image-1", "high", "high"),
            new CatalogStudioProperties.Upload(5, 10_485_760, List.of("image/jpeg", "image/png", "image/webp")),
            new CatalogStudioProperties.Security(60, 10),
            new CatalogStudioProperties.Seed("a@test.local", "x", "s@test.local", "y"),
            new CatalogStudioProperties.Mail(false, "zoho", "smtp.zoho.in", 587, "", "", "", "Catalog Studio", true,
                    "https://api.zeptomail.in/v1.1/email", "", ""),
            new CatalogStudioProperties.Otp(false, 6, 10, 5, 60, true),
            new CatalogStudioProperties.Google("", ""),
            new CatalogStudioProperties.Billing("919560111849"),
            new CatalogStudioProperties.Tingily("https://engine1.tingily.com", "", "", "", 40),
            new CatalogStudioProperties.Whatsapp(false, "meta", "", "", "", "", "", "body", "en"),
            new CatalogStudioProperties.Sms(false, "zoho", "https://cpaas.zoho.in/v1.1/sms", "", "", "", "", "", "", "", "", "body", "", "", "tpl", "link"),
            new CatalogStudioProperties.MeeshoPanel("https://supplier.meesho.com", false),
            new CatalogStudioProperties.Oms(
                    new CatalogStudioProperties.Oms.Flipkart(false, "", "", ""),
                    new CatalogStudioProperties.Oms.Amazon(false, "", "", "", "A21TJRUUN4KGV", "", true, "", "https://www.catalogstudio.in/api/v1/marketplaces/amazon/callback", "https://sellercentral.amazon.in", true),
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
                    List.of()),
                new CatalogStudioProperties.Modules(true, "catalog-studio-internal")
    ));

    @Test
    void rejectsInvalidMimeType() {
        MockMultipartFile file = new MockMultipartFile("images", "note.txt", "text/plain", "hello".getBytes());
        assertThatThrownBy(() -> storage.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("JPG");
    }

    @Test
    void storesJpegImage() {
        byte[] jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02};
        MockMultipartFile file = new MockMultipartFile("images", "shirt.jpg", "image/jpeg", jpeg);
        var stored = storage.store(file);
        org.assertj.core.api.Assertions.assertThat(stored.storageKey()).endsWith(".jpg");
        org.assertj.core.api.Assertions.assertThat(stored.publicUrl()).contains("/api/v1/files/");
        storage.delete(stored.storageKey());
    }
}
