package com.catalogstudio.email.campaigns;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ZohoCampaignsTemplateTest {

    @Test
    void convertsPerRecipientPlaceholdersToZohoMergeTags() {
        String html = ZohoCampaignsTemplate.toMergeHtml(
                "Hi {{name}}, plan {{plan}} ends {{endDate}} ({{daysLeft}} days). Open {{loginLink}}.",
                Map.of("loginLink", "https://www.catalogstudio.in/subscription", "plan", "SHOULD_NOT_WIN"));
        assertThat(html).isEqualTo(
                "Hi $[FNAME|there]$, plan $[UD:CSPLAN||]$ ends $[UD:CSENDDATE||]$ "
                        + "($[UD:CSDAYSLEFT|0|0]$ days). Open https://www.catalogstudio.in/subscription.");
    }

    @Test
    void contactFieldsUseZohoDisplayNames() {
        Map<String, String> fields = ZohoCampaignsTemplate.contactFields(
                "Asha@Example.com",
                "Asha",
                Map.of("plan", "Growth", "endDate", "2026-12-31", "daysLeft", "6"));
        assertThat(fields.get("Contact Email")).isEqualTo("asha@example.com");
        assertThat(fields.get("First Name")).isEqualTo("Asha");
        assertThat(fields.get("CSPLAN")).isEqualTo("Growth");
        assertThat(fields.get("CSENDDATE")).isEqualTo("2026-12-31");
        assertThat(fields.get("CSDAYSLEFT")).isEqualTo("6");
    }
}
