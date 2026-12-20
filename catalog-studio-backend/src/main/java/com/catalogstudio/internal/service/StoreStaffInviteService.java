package com.catalogstudio.internal.service;

import com.catalogstudio.auth.entity.PasswordResetToken;
import com.catalogstudio.auth.repository.PasswordResetTokenRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.common.util.TokenHasher;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.internal.dto.StoreStaffInviteRequest;
import com.catalogstudio.internal.dto.StoreStaffInviteResponse;
import com.catalogstudio.subscription.service.SubscriptionAccessService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoreStaffInviteService {

    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenRepository passwordTokenRepository;
    private final TemplatedEmailService templatedEmailService;
    private final CatalogStudioProperties properties;
    private final SubscriptionAccessService subscriptionAccessService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public StoreStaffInviteResponse invite(StoreStaffInviteRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        boolean created = false;
        String temporaryPassword = randomPassword();

        if (user == null) {
            String local = email.contains("@") ? email.substring(0, email.indexOf('@')) : "user";
            String name = StringUtils.hasText(local) ? local : "Store user";
            user = userRepository.save(User.builder()
                    .uuid(UUID.randomUUID())
                    .name(name)
                    .email(email)
                    .passwordHash(passwordEncoder.encode(temporaryPassword))
                    .role(User.Role.TEAM_MEMBER)
                    .status(User.UserStatus.ACTIVE)
                    .emailVerified(true)
                    .mobileVerified(false)
                    .authProvider("LOCAL")
                    .build());
            subscriptionAccessService.assignSignupPlan(user, null);
            created = true;
        } else {
            if (user.isStaff()) {
                throw ApiException.badRequest("Cannot invite an admin account as store staff.");
            }
            if (user.getStatus() == User.UserStatus.DISABLED) {
                throw ApiException.badRequest("This account is disabled.");
            }
            // Rotate a temporary password so the invite email always has usable credentials.
            user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
            userRepository.save(user);
        }

        String resetToken = TokenHasher.randomToken(32);
        passwordTokenRepository.invalidateUnusedForUser(user.getId());
        passwordTokenRepository.save(PasswordResetToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(resetToken))
                .expiresAt(Instant.now().plus(2, ChronoUnit.HOURS))
                .build());
        String resetLink = properties.cors().publicAppOrigin() + "/reset-password?token=" + resetToken;

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", user.getName() == null ? "there" : user.getName());
        vars.put("email", user.getEmail());
        vars.put("storeName", request.storeName());
        vars.put("roleLabel", request.roleLabel());
        vars.put("invitedByName", StringUtils.hasText(request.invitedByName()) ? request.invitedByName() : "Store owner");
        vars.put("temporaryPassword", temporaryPassword);
        vars.put("resetLink", resetLink);
        vars.put("expiresMinutes", "120");
        vars.put("appName", "Catalog Studio");
        boolean sent = templatedEmailService.send("store-staff-invite", user.getEmail(), vars);
        if (!sent) {
            log.warn("Store staff invite email was not delivered to {}", user.getEmail());
            if (properties.otp().logCode()) {
                log.info("Store staff invite temp password for {} is {} reset={}", user.getEmail(), temporaryPassword, resetLink);
            }
        }

        return new StoreStaffInviteResponse(user.getId(), user.getEmail(), user.getName(), created);
    }

    private String randomPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(PASSWORD_CHARS.charAt(secureRandom.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
