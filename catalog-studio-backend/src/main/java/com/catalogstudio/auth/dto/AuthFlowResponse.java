package com.catalogstudio.auth.dto;

import java.util.UUID;

public record AuthFlowResponse(
        boolean otpRequired,
        UUID challengeId,
        String maskedEmail,
        int otpExpiresInSeconds,
        int resendAfterSeconds,
        String purpose,
        AuthResponse session,
        String channel,
        String maskedDestination,
        String deliveryNote
) {
    public static AuthFlowResponse otp(OtpChallengeView challenge) {
        return new AuthFlowResponse(
                true,
                challenge.challengeId(),
                challenge.maskedEmail(),
                challenge.otpExpiresInSeconds(),
                challenge.resendAfterSeconds(),
                challenge.purpose(),
                null,
                challenge.channel(),
                challenge.maskedDestination(),
                challenge.deliveryNote()
        );
    }

    public static AuthFlowResponse session(AuthResponse session) {
        return new AuthFlowResponse(false, null, null, 0, 0, null, session, null, null, null);
    }

    public record OtpChallengeView(
            UUID challengeId,
            String maskedEmail,
            int otpExpiresInSeconds,
            int resendAfterSeconds,
            String purpose,
            String channel,
            String maskedDestination,
            String deliveryNote
    ) {
        public OtpChallengeView(
                UUID challengeId,
                String maskedEmail,
                int otpExpiresInSeconds,
                int resendAfterSeconds,
                String purpose
        ) {
            this(challengeId, maskedEmail, otpExpiresInSeconds, resendAfterSeconds, purpose,
                    "EMAIL", maskedEmail, "We sent a code to your email");
        }
    }
}
