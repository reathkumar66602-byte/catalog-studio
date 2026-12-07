package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.events.CatalogStudioExchanges;
import com.catalogstudio.events.supplier.WholesaleOtpEmailEvent;
import com.catalogstudio.wholesale.entity.WholesaleOtpChallenge;
import com.catalogstudio.wholesale.repository.WholesaleOtpChallengeRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class WholesaleOtpService {

    public static final Duration TTL = Duration.ofMinutes(10);

    private final WholesaleOtpChallengeRepository otpRepository;
    private final Optional<RabbitTemplate> rabbitTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public WholesaleOtpService(
            WholesaleOtpChallengeRepository otpRepository,
            @Autowired(required = false) RabbitTemplate rabbitTemplate) {
        this.otpRepository = otpRepository;
        this.rabbitTemplate = Optional.ofNullable(rabbitTemplate);
    }

    public record IssuedOtp(UUID challengeId, Instant expiresAt, String emailMasked) {}

    @Transactional
    public IssuedOtp issue(
            WholesaleOtpChallenge.Purpose purpose,
            Long principalId,
            String email,
            String payloadCanonical,
            Long orderId,
            Long storeId,
            String contextLabel
    ) {
        if (!StringUtils.hasText(email)) {
            throw ApiException.badRequest("Email is required to send OTP");
        }
        String code = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
        Instant now = Instant.now();
        WholesaleOtpChallenge challenge = otpRepository.save(WholesaleOtpChallenge.builder()
                .purpose(purpose)
                .principalId(principalId)
                .email(email.trim().toLowerCase(Locale.ROOT))
                .codeHash(sha256(code))
                .payloadHash(StringUtils.hasText(payloadCanonical) ? sha256(payloadCanonical) : null)
                .orderId(orderId)
                .storeId(storeId)
                .expiresAt(now.plus(TTL))
                .build());

        WholesaleOtpEmailEvent event = new WholesaleOtpEmailEvent(
                WholesaleOtpEmailEvent.TYPE,
                challenge.getEmail(),
                purpose.name(),
                code,
                contextLabel,
                challenge.getExpiresAt(),
                now);
        rabbitTemplate.ifPresentOrElse(
                tpl -> {
                    try {
                        tpl.convertAndSend(
                                CatalogStudioExchanges.DOMAIN_EVENTS,
                                CatalogStudioExchanges.ROUTING_WHOLESALE_ORDER_PLACED,
                                event);
                    } catch (Exception ex) {
                        log.warn("Failed to publish OTP email event: {}", ex.toString());
                    }
                },
                () -> log.info(
                        "Messaging disabled; wholesale OTP for {} purpose={} code={} (dev only)",
                        maskEmail(challenge.getEmail()),
                        purpose,
                        code));

        return new IssuedOtp(challenge.getUuid(), challenge.getExpiresAt(), maskEmail(challenge.getEmail()));
    }

    @Transactional
    public WholesaleOtpChallenge consume(
            UUID challengeId,
            Long principalId,
            WholesaleOtpChallenge.Purpose purpose,
            String code,
            String payloadCanonical
    ) {
        WholesaleOtpChallenge challenge = otpRepository.findByUuid(challengeId)
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired OTP challenge"));
        if (!purpose.equals(challenge.getPurpose()) || !principalId.equals(challenge.getPrincipalId())) {
            throw ApiException.badRequest("Invalid or expired OTP challenge");
        }
        if (challenge.getConsumedAt() != null) {
            throw ApiException.conflict("OTP already used");
        }
        if (challenge.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("OTP expired. Request a new code");
        }
        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            throw ApiException.badRequest("Too many OTP attempts. Request a new code");
        }
        if (StringUtils.hasText(challenge.getPayloadHash())) {
            String expected = sha256(payloadCanonical == null ? "" : payloadCanonical);
            if (!expected.equals(challenge.getPayloadHash())) {
                throw ApiException.badRequest("Bank details changed after OTP was sent. Request a new OTP");
            }
        }
        challenge.setAttempts(challenge.getAttempts() + 1);
        if (!sha256(code == null ? "" : code.trim()).equals(challenge.getCodeHash())) {
            otpRepository.save(challenge);
            throw ApiException.badRequest("Incorrect OTP");
        }
        challenge.setConsumedAt(Instant.now());
        return otpRepository.save(challenge);
    }

    public static String bankPayload(
            String accountName,
            String accountNumber,
            String bankName,
            String ifsc,
            String branch
    ) {
        return String.join(
                "|",
                norm(accountName),
                norm(accountNumber),
                norm(bankName),
                norm(ifsc).toUpperCase(Locale.ROOT),
                norm(branch));
    }

    public static String maskEmail(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        String visible = local.length() <= 2 ? local.charAt(0) + "*" : local.substring(0, 2) + "***";
        return visible + "@" + domain;
    }

    public static String maskAccount(String accountNumber) {
        if (!StringUtils.hasText(accountNumber)) {
            return null;
        }
        String digits = accountNumber.replaceAll("\\s+", "");
        if (digits.length() <= 4) {
            return "****";
        }
        return "****" + digits.substring(digits.length() - 4);
    }

    private static String norm(String value) {
        return value == null ? "" : value.trim();
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
