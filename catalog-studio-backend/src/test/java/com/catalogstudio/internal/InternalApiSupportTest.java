package com.catalogstudio.internal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InternalApiSupportTest {

    @Test
    void constantTimeEquals_matchesEqualSecrets() {
        assertTrue(InternalApiSupport.constantTimeEquals("secret-one", "secret-one"));
    }

    @Test
    void constantTimeEquals_rejectsDifferentSecrets() {
        assertFalse(InternalApiSupport.constantTimeEquals("secret-one", "secret-two"));
        assertFalse(InternalApiSupport.constantTimeEquals("short", "longer-secret"));
    }
}
