package com.catalogstudio.events.supplier;

import java.time.Instant;

/** Deliver a short-lived OTP for wholesale bank verification. */
public record WholesaleOtpEmailEvent(
        String type,
        String email,
        String purpose,
        String code,
        String contextLabel,
        Instant expiresAt,
        Instant occurredAt
) {
    public static final String TYPE = "OTP_EMAIL";
}
