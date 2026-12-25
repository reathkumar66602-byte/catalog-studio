package com.catalogstudio.email.campaigns;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ZohoCampaignsClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void acceptsTopLevelAndNestedSuccessCodes() throws Exception {
        assertThat(ZohoCampaignsClient.isSuccess(mapper.readTree("{\"status\":\"success\",\"code\":\"0\"}"))).isTrue();
        assertThat(ZohoCampaignsClient.isSuccess(mapper.readTree(
                "{\"response\":{\"code\":\"200\",\"campaign_status\":\"inprogress\"}}"))).isTrue();
        assertThat(ZohoCampaignsClient.isSuccess(mapper.readTree("{\"code\":\"6606\",\"message\":\"No lists\"}"))).isFalse();
    }
}
