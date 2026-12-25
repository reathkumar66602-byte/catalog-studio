package com.catalogstudio.email.campaigns;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ZohoCampaignsPropertiesTest {

    @Test
    void configuredRequiresEnabledClientAndRefreshToken() {
        ZohoCampaignsProperties missing = new ZohoCampaignsProperties(
                true, "", "secret", "refresh", null, null, null, null, null);
        assertThat(missing.configured()).isFalse();

        ZohoCampaignsProperties missingTopic = new ZohoCampaignsProperties(
                true, "id", "secret", "refresh", null, null, null, null, null);
        assertThat(missingTopic.configured()).isFalse();

        ZohoCampaignsProperties ready = new ZohoCampaignsProperties(
                true, "id", "secret", "refresh", null, null, null, null, "411048000000021009");
        assertThat(ready.configured()).isTrue();
        assertThat(ready.resolvedAccountsUrl()).isEqualTo("https://accounts.zoho.in");
        assertThat(ready.resolvedApiBaseUrl()).isEqualTo("https://campaigns.zoho.in/api/v1.1");
        assertThat(ready.resolvedFromEmail()).isEqualTo("support@catalogstudio.in");
    }

    @Test
    void disabledFlagBlocksConfiguration() {
        ZohoCampaignsProperties disabled = new ZohoCampaignsProperties(
                false, "id", "secret", "refresh", "https://accounts.zoho.in/", "https://campaigns.zoho.in/api/v1.1/",
                "hello@catalogstudio.in", "Catalog Studio", "topic");
        assertThat(disabled.configured()).isFalse();
        assertThat(disabled.resolvedAccountsUrl()).isEqualTo("https://accounts.zoho.in");
        assertThat(disabled.resolvedApiBaseUrl()).isEqualTo("https://campaigns.zoho.in/api/v1.1");
    }
}
