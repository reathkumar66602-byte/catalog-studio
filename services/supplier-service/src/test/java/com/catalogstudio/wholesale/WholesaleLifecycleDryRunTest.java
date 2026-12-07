package com.catalogstudio.wholesale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.service.WholesaleOtpService;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Compile-time / unit dry-run for enterprise lifecycle contracts (no DB). */
class WholesaleLifecycleDryRunTest {

    @Test
    void statusEnumContainsEnterpriseLifecycle() {
        Set<WholesaleOrder.Status> statuses = EnumSet.allOf(WholesaleOrder.Status.class);
        assertTrue(statuses.contains(WholesaleOrder.Status.READY_FOR_DISPATCH));
        assertTrue(statuses.contains(WholesaleOrder.Status.DISPATCHED));
        assertTrue(statuses.contains(WholesaleOrder.Status.REFUND_INITIATED));
        assertTrue(statuses.contains(WholesaleOrder.Status.EXCHANGE_DISPATCHED));
        assertEquals(21, statuses.size());
    }

    @Test
    void bankPayloadIsStableForOtpBinding() {
        String a = WholesaleOtpService.bankPayload("Acme", "1234567890", "HDFC", "HDFC0001234", "Pune");
        String b = WholesaleOtpService.bankPayload("Acme", "1234567890", "HDFC", "hdfc0001234", "Pune");
        assertEquals(a, b);
        assertFalse(a.isBlank());
    }

    @Test
    void accountMaskKeepsLast4() {
        assertEquals("****7890", WholesaleOtpService.maskAccount("1234567890"));
    }
}
