package com.catalogstudio.user.service;

import com.catalogstudio.auth.dto.AuthFlowResponse;
import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.otp.entity.OtpChallenge;
import com.catalogstudio.otp.service.OtpService;
import com.catalogstudio.user.MobileNumbers;
import com.catalogstudio.user.dto.MobileOtpCapabilitiesResponse;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class MobileVerificationService {

    private final UserRepository userRepository;
    private final OtpService otpService;
    private final SmsOutboundService smsOutboundService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final CatalogStudioProperties properties;

    public MobileOtpCapabilitiesResponse capabilities() {
        boolean sms = smsOutboundService.otpConfigured();
        boolean wa = whatsAppOutboundService.otpConfigured();
        // Prefer WhatsApp OTP (currently reliable); SMS remains available as fallback.
        String recommended = wa ? "WHATSAPP" : (sms ? "SMS" : "WHATSAPP");
        String guide = """
                Signup verifies email and mobile with OTP. \
                SMS: CATALOGSTUDIO_SMS_TEMPLATE_KEY_OTP must match the approved DLT OTP body. \
                WhatsApp: set CATALOGSTUDIO_WHATSAPP_OTP_TEMPLATE_ALIAS to a Meta Authentication template \
                (promo templates cannot send OTP codes).
                """;
        return new MobileOtpCapabilitiesResponse(
                sms,
                wa,
                smsOutboundService.otpCapabilityMessage(),
                whatsAppOutboundService.otpCapabilityMessage(),
                recommended,
                guide.trim());
    }

    public OtpChallenge.Channel parseChannel(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw ApiException.badRequest("Choose SMS or WhatsApp for OTP");
        }
        try {
            OtpChallenge.Channel channel = OtpChallenge.Channel.valueOf(raw.trim().toUpperCase());
            if (channel == OtpChallenge.Channel.EMAIL) {
                throw ApiException.badRequest("Choose SMS or WhatsApp for mobile OTP");
            }
            return channel;
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("channel must be SMS or WHATSAPP");
        }
    }

    public void ensureChannelReady(OtpChallenge.Channel channel) {
        if (channel == OtpChallenge.Channel.SMS && !smsOutboundService.otpConfigured()) {
            throw ApiException.unavailable(smsOutboundService.otpCapabilityMessage());
        }
        if (channel == OtpChallenge.Channel.WHATSAPP && !whatsAppOutboundService.otpConfigured()) {
            throw ApiException.unavailable(whatsAppOutboundService.otpCapabilityMessage());
        }
    }

    /**
     * Preferred channel for register step-2 (mobile OTP). Never returns EMAIL.
     * WhatsApp only when a dedicated Authentication OTP template is configured —
     * promo templates cause Meta HTTP 400 for OTP codes.
     */
    public OtpChallenge.Channel resolveRegisterMobileChannel(String requested) {
        if (StringUtils.hasText(requested)) {
            try {
                OtpChallenge.Channel channel = OtpChallenge.Channel.valueOf(requested.trim().toUpperCase());
                if (channel == OtpChallenge.Channel.WHATSAPP && whatsAppOutboundService.otpConfigured()) {
                    return OtpChallenge.Channel.WHATSAPP;
                }
                if (channel == OtpChallenge.Channel.SMS && smsOutboundService.otpConfigured()) {
                    return OtpChallenge.Channel.SMS;
                }
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        if (whatsAppOutboundService.otpConfigured()) {
            return OtpChallenge.Channel.WHATSAPP;
        }
        if (smsOutboundService.otpConfigured()) {
            return OtpChallenge.Channel.SMS;
        }
        // Last resort — WhatsApp path still attempted; deliver will surface a clear error + resend.
        return OtpChallenge.Channel.WHATSAPP;
    }

    /**
     * Prefer SMS/WhatsApp when templates are ready; otherwise EMAIL so signup still completes
     * (mobile is stored, verify later in Settings once OTP templates are approved).
     */
    public OtpChallenge.Channel resolveRegisterChannel(String requested, String mobile) {
        if (!StringUtils.hasText(mobile)) {
            return OtpChallenge.Channel.EMAIL;
        }
        if (StringUtils.hasText(requested)) {
            OtpChallenge.Channel channel = parseChannel(requested);
            if (channel == OtpChallenge.Channel.SMS && smsOutboundService.otpConfigured()) {
                return OtpChallenge.Channel.SMS;
            }
            if (channel == OtpChallenge.Channel.WHATSAPP && whatsAppOutboundService.otpConfigured()) {
                return OtpChallenge.Channel.WHATSAPP;
            }
            return OtpChallenge.Channel.EMAIL;
        }
        if (whatsAppOutboundService.otpConfigured()) {
            return OtpChallenge.Channel.WHATSAPP;
        }
        if (smsOutboundService.otpConfigured()) {
            return OtpChallenge.Channel.SMS;
        }
        return OtpChallenge.Channel.EMAIL;
    }

    @Transactional
    public AuthFlowResponse.OtpChallengeView sendForUser(
            User user, String rawMobile, String rawChannel, String ip, String userAgent
    ) {
        String mobile = MobileNumbers.requireMobile(rawMobile);
        OtpChallenge.Channel channel = parseChannel(rawChannel);
        ensureChannelReady(channel);
        boolean sameAsCurrent = false;
        try {
            sameAsCurrent = StringUtils.hasText(user.getMobile())
                    && MobileNumbers.requireMobile(user.getMobile()).equals(mobile)
                    && user.isMobileVerified();
        } catch (RuntimeException ignored) {
            sameAsCurrent = false;
        }
        if (sameAsCurrent) {
            throw ApiException.badRequest("This mobile number is already verified on your account");
        }
        OtpChallenge.Purpose purpose = user.isMobileVerified()
                ? OtpChallenge.Purpose.UPDATE_MOBILE
                : OtpChallenge.Purpose.VERIFY_MOBILE;
        OtpService.IssuedOtp issued = otpService.createChallenge(
                user, purpose, channel, mobile, false, "Mobile verify", ip, userAgent);
        otpService.deliver(issued);
        return toView(issued);
    }

    @Transactional
    public User verifyAndApply(User user, UUID challengeId, String otp) {
        OtpChallenge challenge = otpService.consume(challengeId, otp);
        if (challenge.getPurpose() != OtpChallenge.Purpose.VERIFY_MOBILE
                && challenge.getPurpose() != OtpChallenge.Purpose.UPDATE_MOBILE
                && challenge.getPurpose() != OtpChallenge.Purpose.REGISTER) {
            throw ApiException.badRequest("This OTP is not for mobile verification");
        }
        if (challenge.getUser() == null || !challenge.getUser().getId().equals(user.getId())) {
            throw ApiException.forbidden("OTP does not belong to this account");
        }
        if (!StringUtils.hasText(challenge.getMobile())) {
            throw ApiException.badRequest("OTP session has no mobile number");
        }
        String mobile = MobileNumbers.requireMobile(challenge.getMobile());
        user.setMobile(mobile);
        user.setMobileVerified(true);
        return userRepository.save(user);
    }

    public AuthFlowResponse.OtpChallengeView toView(OtpService.IssuedOtp issued) {
        OtpChallenge challenge = issued.challenge();
        int expires = (int) Math.max(1, Duration.between(Instant.now(), challenge.getExpiresAt()).toSeconds());
        String destination = challenge.getChannel() == OtpChallenge.Channel.EMAIL
                ? maskEmail(challenge.getEmail())
                : MobileNumbers.mask(challenge.getMobile());
        return new AuthFlowResponse.OtpChallengeView(
                challenge.getUuid(),
                destination,
                expires,
                properties.otp().resendSeconds(),
                challenge.getPurpose().name(),
                challenge.getChannel().name(),
                destination,
                deliveryNote(challenge.getChannel())
        );
    }

    private static String deliveryNote(OtpChallenge.Channel channel) {
        return switch (channel) {
            case SMS -> "Enter the code we sent by SMS.";
            case WHATSAPP -> "Enter the code we sent on WhatsApp.";
            case EMAIL -> "Enter the code we sent to your email.";
        };
    }

    private static String maskEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return "***";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + email.substring(Math.max(at, 0));
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
