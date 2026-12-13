package com.catalogstudio.marketplace.meesho;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HttpMeeshoPanelClientAuthTest {

    @Test
    void detectsAkamaiAccessDeniedAsWafNotBadPassword() {
        String body = """
                <HTML><HEAD><TITLE>Access Denied</TITLE></HEAD><BODY>
                <H1>Access Denied</H1>
                You don't have permission to access the server.
                https://errors.edgesuite.net/18.d14ad217
                </BODY></HTML>
                """;
        assertThat(HttpMeeshoPanelClient.isWafBlock(403, body)).isTrue();
        assertThat(HttpMeeshoPanelClient.isCredentialReject(403, body)).isFalse();
    }

    @Test
    void detectsJsonInvalidCredentials() {
        assertThat(HttpMeeshoPanelClient.isCredentialReject(401, "{\"message\":\"Invalid credentials\"}")).isTrue();
        assertThat(HttpMeeshoPanelClient.isCredentialReject(200, "{\"error\":\"invalid password\"}")).isTrue();
        assertThat(HttpMeeshoPanelClient.isWafBlock(401, "{\"error\":\"invalid password\"}")).isFalse();
    }
}
