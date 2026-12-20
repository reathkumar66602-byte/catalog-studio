package com.catalogstudio.otp.service;

import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.common.util.TokenHasher;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.otp.entity.OtpChallenge;
import com.catalogstudio.otp.repository.OtpChallengeRepository;
import com.catalogstudio.user.MobileNumbers;
import com.catalogstudio.user.entity.User;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpChallengeRepository challengeRepository;
    private final TemplatedEmailService templatedEmailService;
    private final SmsOutboundService smsOutboundService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final CatalogStudioProperties properties;
    private final PlatformTransactionManager transactionManager;

    @Transactional
    public IssuedOtp createChallenge(
            User user,
            OtpChallenge.Purpose purpose,
            OtpChallenge.Channel channel,
            String mobile,
            boolean rememberDevice,
            String deviceName,
            String ip,
            String userAgent
    ) {
        CatalogStudioProperties.Otp otp = properties.otp();
        String code = generateCode(otp.length());
        OtpChallenge.Channel resolved = channel == null ? OtpChallenge.Channel.EMAIL : channel;
        // Honour SMS when the DLT OTP template is configured. WhatsApp is fallback only.
        if (resolved == OtpChallenge.Channel.SMS && !smsOutboundService.otpConfigured()
                && whatsAppOutboundService.otpConfigured()) {
            resolved = OtpChallenge.Channel.WHATSAPP;
        }
        String normalizedMobile = StringUtils.hasText(mobile) ? MobileNumbers.requireMobile(mobile) : null;
        if (resolved != OtpChallenge.Channel.EMAIL && !StringUtils.hasText(normalizedMobile)) {
            throw ApiException.badRequest("Mobile number is required for SMS / WhatsApp OTP");
        }
        OtpChallenge challenge = challengeRepository.save(OtpChallenge.builder()
                .user(user)
                .email(user.getEmail())
                .mobile(normalizedMobile)
                .channel(resolved)
                .purpose(purpose)
                .codeHash(TokenHasher.sha256(code))
                .expiresAt(Instant.now().plus(otp.ttlMinutes(), ChronoUnit.MINUTES))
                .attempts(0)
                .maxAttempts(otp.maxAttempts())
                .rememberDevice(rememberDevice)
                .deviceName(deviceName)
                .ipAddress(ip)
                .userAgent(userAgent)
                .lastSentAt(Instant.now())
                .build());
        return new IssuedOtp(challenge, user, code);
    }

    /** Back-compat: email OTP challenge. */
    @Transactional
    public IssuedOtp createChallenge(User user, OtpChallenge.Purpose purpose, boolean rememberDevice, String deviceName,
                                     String ip, String userAgent) {
        return createChallenge(user, purpose, OtpChallenge.Channel.EMAIL, null, rememberDevice, deviceName, ip, userAgent);
    }

    public void deliver(IssuedOtp issued) {
        send(issued.challenge(), issued.user(), issued.code());
    }

    public void deliverEmail(IssuedOtp issued) {
        deliver(issued);
    }

    @Transactional
    public IssuedOtp issue(User user, OtpChallenge.Purpose purpose, boolean rememberDevice, String deviceName,
                              String ip, String userAgent) {
        IssuedOtp issued = createChallenge(user, purpose, rememberDevice, deviceName, ip, userAgent);
        deliver(issued);
        return issued;
    }

    public IssuedOtp issueOutsideTransaction(User user, OtpChallenge.Purpose purpose, boolean rememberDevice,
                                             String deviceName, String ip, String userAgent) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        IssuedOtp issued = tx.execute(status ->
                createChallenge(user, purpose, rememberDevice, deviceName, ip, userAgent));
        if (issued == null) {
            throw ApiException.unavailable("Could not create verification challenge");
        }
        deliver(issued);
        return issued;
    }

    public IssuedOtp resendIssued(UUID challengeId) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        IssuedOtp issued = tx.execute(status -> {
            // Allow expired challenges on resend — that is exactly when users click Resend.
            // Only block invalid / already-consumed sessions.
            OtpChallenge challenge = requireResendable(challengeId);
            CatalogStudioProperties.Otp otp = properties.otp();
            Instant lastSent = challenge.getLastSentAt() == null ? Instant.EPOCH : challenge.getLastSentAt();
            Instant earliest = lastSent.plusSeconds(otp.resendSeconds());
            if (Instant.now().isBefore(earliest)) {
                long wait = Math.max(1, Duration.between(Instant.now(), earliest).toSeconds());
                throw ApiException.tooManyRequests("Please wait " + wait + " seconds before requesting another OTP");
            }
            String code = generateCode(otp.length());
            challenge.setCodeHash(TokenHasher.sha256(code));
            challenge.setExpiresAt(Instant.now().plus(otp.ttlMinutes(), ChronoUnit.MINUTES));
            challenge.setAttempts(0);
            challenge.setLastSentAt(Instant.now());
            if (challenge.getChannel() == OtpChallenge.Channel.SMS && !smsOutboundService.otpConfigured()
                    && whatsAppOutboundService.otpConfigured()) {
                challenge.setChannel(OtpChallenge.Channel.WHATSAPP);
            }
            User user = challenge.getUser();
            if (user != null) {
                user.getEmail();
                user.getName();
                user.getUsername();
            }
            return new IssuedOtp(challenge, user, code);
        });
        if (issued == null) {
            throw ApiException.unavailable("Could not resend verification code");
        }
        deliver(issued);
        return issued;
    }

    @Transactional
    public OtpChallenge resend(UUID challengeId) {
        return resendIssued(challengeId).challenge();
    }

    @Transactional
    public OtpChallenge consume(UUID challengeId, String code) {
        OtpChallenge challenge = requireOpen(challengeId);
        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            throw ApiException.badRequest("Too many incorrect OTP attempts. Request a new code");
        }
        challenge.setAttempts(challenge.getAttempts() + 1);
        if (code == null || !challenge.getCodeHash().equals(TokenHasher.sha256(code.trim()))) {
            throw ApiException.badRequest("Invalid OTP");
        }
        challenge.setConsumedAt(Instant.now());
        return challenge;
    }

    private OtpChallenge requireOpen(UUID challengeId) {
        OtpChallenge challenge = requireResendable(challengeId);
        if (challenge.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("OTP has expired. Request a new code");
        }
        return challenge;
    }

    /** Valid challenge that can receive a new code (expired OK; consumed not OK). */
    private OtpChallenge requireResendable(UUID challengeId) {
        OtpChallenge challenge = challengeRepository.findByUuid(challengeId)
                .orElseThrow(() -> ApiException.badRequest("OTP session is invalid"));
        if (challenge.isConsumed()) {
            throw ApiException.badRequest("OTP has already been used");
        }
        return challenge;
    }

    private void send(OtpChallenge challenge, User user, String code) {
        OtpChallenge.Channel channel = challenge.getChannel() == null
                ? OtpChallenge.Channel.EMAIL
                : challenge.getChannel();
        if (channel == OtpChallenge.Channel.SMS && !smsOutboundService.otpConfigured()
                && whatsAppOutboundService.otpConfigured()) {
            channel = OtpChallenge.Channel.WHATSAPP;
        }
        if (properties.otp().logCode()) {
            log.info("OTP for {} [{}]/{}] is {}",
                    challenge.getEmail(), channel, challenge.getPurpose(), code);
        }
        switch (channel) {
            case SMS -> {
                String err = smsOutboundService.sendOtp(
                        challenge.getMobile(), code, properties.otp().ttlMinutes());
                if (err != null) {
                    log.error("OTP SMS failed for {}: {}", challenge.getMobile(), err);
                    throw ApiException.unavailable(sanitizeProviderError("SMS", err));
                }
                log.info("OTP SMS queued for {} [{}]", challenge.getMobile(), challenge.getPurpose());
            }
            case WHATSAPP -> {
                String err = whatsAppOutboundService.sendOtp(challenge.getMobile(), code);
                if (err != null) {
                    log.error("OTP WhatsApp failed for {}: {}", challenge.getMobile(), err);
                    throw ApiException.unavailable(sanitizeProviderError("WhatsApp", err));
                }
                log.info("OTP WhatsApp queued for {} [{}]", challenge.getMobile(), challenge.getPurpose());
            }
            case EMAIL -> sendEmail(challenge, user, code);
        }
    }

    private void sendEmail(OtpChallenge challenge, User user, String code) {
        if (properties.mail() != null && !properties.mail().enabled()) {
            log.error("OTP email skipped: mail is disabled (MAIL_ENABLED=false)");
            throw ApiException.unavailable("Email sending is disabled. Contact support or try again later.");
        }
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("otp", code);
        vars.put("name", user.getName());
        vars.put("username", user.getUsername() == null ? user.getName() : user.getUsername());
        vars.put("email", user.getEmail());
        vars.put("appName", "Catalog Studio");
        vars.put("expiresMinutes", String.valueOf(properties.otp().ttlMinutes()));
        String slug = switch (challenge.getPurpose()) {
            case REGISTER, VERIFY_MOBILE, UPDATE_MOBILE -> "otp-register";
            case LOGIN -> "otp-login";
            case VERIFY_EMAIL -> "otp-verify-email";
        };
        boolean sent = templatedEmailService.send(slug, user.getEmail(), vars);
        if (!sent) {
            log.error("OTP email was not delivered to {} via {}", user.getEmail(),
                    properties.mail() == null ? "unknown" : properties.mail().resolvedHost());
            throw ApiException.unavailable("We could not send the verification email. Please try again in a minute.");
        }
        log.info("OTP email queued for {} [{}]", challenge.getEmail(), challenge.getPurpose());
    }

    private String generateCode(int length) {
        int digits = Math.max(4, Math.min(length, 8));
        int bound = (int) Math.pow(10, digits);
        int min = (int) Math.pow(10, digits - 1);
        return String.valueOf(min + RANDOM.nextInt(bound - min));
    }

    private static String sanitizeProviderError(String channel, String err) {
        if (err == null || err.isBlank()) {
            return channel + " OTP could not be sent. Please try again.";
        }
        String lower = err.toLowerCase();
        if (lower.contains("oauthexception")
                || lower.contains("invalid parameter")
                || lower.contains("fbtrace")
                || lower.contains("http 400")) {
            return channel
                    + " could not send the OTP (provider rejected the template). "
                    + "Use SMS for mobile OTP, or continue with email.";
        }
        if (err.length() > 220) {
            return channel + " OTP send failed. Please try Resend in a minute.";
        }
        return err;
    }

    public record IssuedOtp(OtpChallenge challenge, User user, String code) {}
}
