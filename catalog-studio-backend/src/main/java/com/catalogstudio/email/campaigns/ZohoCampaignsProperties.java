package com.catalogstudio.email.campaigns;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "catalogstudio.zoho-campaigns")
public record ZohoCampaignsProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret,
        @DefaultValue("") String refreshToken,
        @DefaultValue("https://accounts.zoho.in") String accountsUrl,
        @DefaultValue("https://campaigns.zoho.in/api/v1.1") String apiBaseUrl,
        @DefaultValue("support@catalogstudio.in") String fromEmail,
        @DefaultValue("Catalog Studio") String fromName,
        @DefaultValue("") String topicId
) {
    public boolean configured() {
        return enabled
                && notBlank(clientId)
                && notBlank(clientSecret)
                && notBlank(refreshToken)
                && notBlank(topicId);
    }

    public String resolvedAccountsUrl() {
        return trimSlash(blankTo(accountsUrl, "https://accounts.zoho.in"));
    }

    public String resolvedApiBaseUrl() {
        return trimSlash(blankTo(apiBaseUrl, "https://campaigns.zoho.in/api/v1.1"));
    }

    public String resolvedFromEmail() {
        return blankTo(fromEmail, "support@catalogstudio.in");
    }

    public String resolvedFromName() {
        return blankTo(fromName, "Catalog Studio");
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String trimSlash(String value) {
        return value.replaceAll("/+$", "");
    }
}
