package com.catalogstudio.auth.service;

import com.catalogstudio.access.service.FeatureAccessService;
import com.catalogstudio.audit.service.AuditService;
import com.catalogstudio.auth.dto.AuthFlowResponse;
import com.catalogstudio.auth.dto.AuthProvidersResponse;
import com.catalogstudio.auth.dto.AuthResponse;
import com.catalogstudio.auth.dto.ForgotPasswordRequest;
import com.catalogstudio.auth.dto.GoogleLoginRequest;
import com.catalogstudio.auth.dto.LoginRequest;
import com.catalogstudio.auth.dto.OtpResendRequest;
import com.catalogstudio.auth.dto.OtpVerifyRequest;
import com.catalogstudio.auth.dto.RegisterRequest;
import com.catalogstudio.auth.dto.ResetPasswordRequest;
import com.catalogstudio.auth.entity.EmailVerificationToken;
import com.catalogstudio.auth.entity.PasswordResetToken;
import com.catalogstudio.auth.entity.UserSession;
import com.catalogstudio.auth.repository.EmailVerificationTokenRepository;
import com.catalogstudio.auth.repository.PasswordResetTokenRepository;
import com.catalogstudio.auth.repository.UserSessionRepository;
import com.catalogstudio.business.entity.Business;
import com.catalogstudio.business.repository.BusinessRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.common.util.TokenHasher;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.referral.service.ReferralService;
import com.catalogstudio.security.AuthUser;
import com.catalogstudio.security.JwtService;
import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.subscription.service.SubscriptionAccessService;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.otp.entity.OtpChallenge;
import com.catalogstudio.otp.service.OtpService;
import com.catalogstudio.user.MobileNumbers;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import com.catalogstudio.user.service.MobileVerificationService;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final BusinessRepository businessRepository;
    private final UserSessionRepository sessionRepository;
    private final EmailVerificationTokenRepository emailTokenRepository;
    private final PasswordResetTokenRepository passwordTokenRepository;
    private final ReferralService referralService;
    private final SubscriptionAccessService subscriptionAccessService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CatalogStudioProperties properties;
    private final AuditService auditService;
    private final OtpService otpService;
    private final MobileVerificationService mobileVerificationService;
    private final TemplatedEmailService templatedEmailService;
    private final FeatureAccessService featureAccessService;
    private final SessionCacheService sessionCacheService;
    private final PlatformTransactionManager transactionManager;
    private final GoogleTokenVerifier googleTokenVerifier;

    public AuthProvidersResponse providers() {
        boolean googleEnabled = properties.google().oauthEnabled();
        return new AuthProvidersResponse(
                googleEnabled,
                googleEnabled ? properties.google().oauthClientId().trim() : "");
    }

    public AuthFlowResponse register(RegisterRequest request, String ip, String userAgent) {
        if (!request.termsAccepted()) {
            throw ApiException.badRequest("You must accept the Terms of Service and Privacy Policy");
        }
        if (!request.password().equals(request.confirmPassword())) {
            throw ApiException.badRequest("Password and confirm password do not match");
        }
        if (StringUtils.hasText(request.confirmEmail())
                && !request.email().trim().equalsIgnoreCase(request.confirmEmail().trim())) {
            throw ApiException.badRequest("Email and confirm email do not match");
        }

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        class RegisterHold {
            OtpService.IssuedOtp issued;
            AuthResponse session;
        }
        RegisterHold hold = new RegisterHold();
        tx.executeWithoutResult(status -> {
            String email = request.email().trim().toLowerCase();
            String username = StringUtils.hasText(request.username()) ? request.username().trim() : null;
            User existing = userRepository.findByEmailIgnoreCase(email).orElse(null);
            if (existing != null && existing.getStatus() != User.UserStatus.PENDING) {
                if (existing.getStatus() == User.UserStatus.DISABLED) {
                    throw ApiException.conflict(
                            "This account was deactivated. You cannot create a new account with this email until it is permanently deleted (about 15 days after deactivation).");
                }
                throw ApiException.conflict("An account with this email already exists");
            }
            if (username != null) {
                boolean usernameTaken = userRepository.findByUsernameIgnoreCase(username)
                        .filter(found -> existing == null || !found.getId().equals(existing.getId()))
                        .isPresent();
                if (usernameTaken) {
                    throw ApiException.conflict("This username is already taken");
                }
            }
            String fallbackName = defaultDisplayNameFromEmail(email);
            String displayName = StringUtils.hasText(request.fullName())
                    ? request.fullName().trim()
                    : (username != null ? username : fallbackName);
            String businessName = StringUtils.hasText(request.businessName())
                    ? request.businessName().trim()
                    : displayName;
            String mobile = MobileNumbers.requireMobile(request.mobile());
            // Mobile OTP channel after email verify. Never use WhatsApp promo templates for OTP.
            OtpChallenge.Channel preferredMobile =
                    mobileVerificationService.resolveRegisterMobileChannel(request.otpChannel());

            User user;
            Instant termsAt = Instant.now();
            String termsVersion = "2026-12-08";
            if (existing != null) {
                user = existing;
                if (username != null) {
                    user.setUsername(username);
                }
                user.setName(displayName);
                user.setMobile(mobile);
                user.setMobileVerified(false);
                user.setPasswordHash(passwordEncoder.encode(request.password()));
                user.setTermsAcceptedAt(termsAt);
                user.setTermsVersion(termsVersion);
            } else {
                user = userRepository.save(User.builder()
                        .name(displayName)
                        .username(username)
                        .email(email)
                        .mobile(mobile)
                        .mobileVerified(false)
                        .passwordHash(passwordEncoder.encode(request.password()))
                        .authProvider("LOCAL")
                        .role(User.Role.SELLER)
                        .status(properties.otp().enabled() ? User.UserStatus.PENDING : User.UserStatus.ACTIVE)
                        .emailVerified(false)
                        .termsAcceptedAt(termsAt)
                        .termsVersion(termsVersion)
                        .build());
                businessRepository.save(Business.builder()
                        .user(user)
                        .businessName(businessName)
                        .build());
                assignPlan(user, request.referralCode());
            }

            String verifyToken = TokenHasher.randomToken(32);
            emailTokenRepository.save(EmailVerificationToken.builder()
                    .user(user)
                    .tokenHash(TokenHasher.sha256(verifyToken))
                    .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                    .build());
            log.info("Email verification token created for {}", user.getEmail());
            auditService.log(user, "USER_REGISTERED", "USER", user.getUuid().toString(), ip, Map.of(
                    "email", user.getEmail(),
                    "mobile", mobile,
                    "otpChannel", preferredMobile.name(),
                    "termsAccepted", true,
                    "termsVersion", termsVersion));
            if (properties.otp().enabled()) {
                // Always verify email first; deviceName carries preferred mobile OTP channel.
                hold.issued = otpService.createChallenge(
                        user,
                        OtpChallenge.Purpose.REGISTER,
                        OtpChallenge.Channel.EMAIL,
                        mobile,
                        false,
                        "Registration|nextMobile=" + preferredMobile.name(),
                        ip,
                        userAgent);
            } else {
                user.setStatus(User.UserStatus.ACTIVE);
                user.setEmailVerified(true);
                user.setMobileVerified(true);
                referralService.unlockRewardIfVerified(user);
                hold.session = issueTokens(user, false, "Registration", ip, userAgent);
            }
        });

        if (hold.issued != null) {
            // Deliver after DB commit — provider latency/failure no longer rolls back the new account.
            otpService.deliver(hold.issued);
            return AuthFlowResponse.otp(mobileVerificationService.toView(hold.issued));
        }
        return AuthFlowResponse.session(hold.session);
    }

    @Transactional
    public AuthFlowResponse login(LoginRequest request, String ip, String userAgent) {
        String identifier = request.identifier();
        if (!StringUtils.hasText(identifier)) {
            throw ApiException.badRequest("Enter your email address");
        }
        User user = findByLogin(identifier);
        if (user.getStatus() == User.UserStatus.DISABLED) {
            throw ApiException.forbidden(
                    "This account was deactivated. Sign-in is locked. You can create a new account with this email only after permanent deletion (about 15 days after deactivation).");
        }
        if (!StringUtils.hasText(user.getPasswordHash())) {
            auditService.log(user, "LOGIN_FAILED", "USER", user.getUuid().toString(), ip,
                    Map.of("reason", "GOOGLE_ONLY_ACCOUNT"));
            throw ApiException.unauthorized(
                    "This account uses Google Sign-In. Continue with Google or use Forgot password to set a password.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.log(user, "LOGIN_FAILED", "USER", user.getUuid().toString(), ip, Map.of());
            throw ApiException.unauthorized("Invalid email or password");
        }
        auditService.log(user, "LOGIN_SUCCESS", "USER", user.getUuid().toString(), ip,
                Map.of("rememberDevice", request.rememberDevice()));
        if (user.getStatus() == User.UserStatus.PENDING) {
            user.setStatus(User.UserStatus.ACTIVE);
        }
        return AuthFlowResponse.session(issueTokens(user, request.rememberDevice(), request.deviceName(), ip, userAgent));
    }

    @Transactional
    public AuthFlowResponse loginWithGoogle(GoogleLoginRequest request, String ip, String userAgent) {
        if (!properties.google().oauthEnabled()) {
            throw ApiException.badRequest("Google Sign-In is not configured on the server");
        }
        GoogleTokenVerifier.VerifiedGoogleUser googleUser =
                googleTokenVerifier.verify(request.idToken(), properties.google().oauthClientId());
        String email = googleUser.email().trim().toLowerCase();

        User user = userRepository.findByGoogleSub(googleUser.sub())
                .or(() -> userRepository.findByEmailIgnoreCase(email))
                .orElse(null);

        if (user != null) {
            if (user.getStatus() == User.UserStatus.DISABLED) {
                throw ApiException.forbidden(
                        "This account was deactivated. Sign-in is locked. You can create a new account with this email only after permanent deletion (about 15 days after deactivation).");
            }
            if (!StringUtils.hasText(user.getGoogleSub())) {
                user.setGoogleSub(googleUser.sub());
            }
            user.setEmailVerified(true);
            if (user.getStatus() == User.UserStatus.PENDING) {
                user.setStatus(User.UserStatus.ACTIVE);
            }
            auditService.log(user, "GOOGLE_LOGIN_SUCCESS", "USER", user.getUuid().toString(), ip,
                    Map.of("rememberDevice", request.rememberDevice()));
        } else {
            String displayName = StringUtils.hasText(googleUser.name())
                    ? googleUser.name().trim()
                    : defaultDisplayNameFromEmail(email);
            if (displayName.length() > 120) {
                displayName = displayName.substring(0, 120);
            }
            Instant termsAt = Instant.now();
            String termsVersion = "2026-12-08";
            user = userRepository.save(User.builder()
                    .name(displayName)
                    .username(null)
                    .email(email)
                    .passwordHash(null)
                    .googleSub(googleUser.sub())
                    .authProvider("GOOGLE")
                    .role(User.Role.SELLER)
                    .status(User.UserStatus.ACTIVE)
                    .emailVerified(true)
                    .termsAcceptedAt(termsAt)
                    .termsVersion(termsVersion)
                    .build());
            businessRepository.save(Business.builder()
                    .user(user)
                    .businessName(displayName)
                    .build());
            assignPlan(user, request.referralCode());
            auditService.log(user, "USER_REGISTERED_GOOGLE", "USER", user.getUuid().toString(), ip, Map.of(
                    "email", user.getEmail(),
                    "authProvider", "GOOGLE",
                    "termsAccepted", true,
                    "termsVersion", termsVersion));
        }

        return AuthFlowResponse.session(issueTokens(user, request.rememberDevice(), request.deviceName(), ip, userAgent));
    }

    private static String defaultDisplayNameFromEmail(String email) {
        int at = email.indexOf('@');
        String local = at > 0 ? email.substring(0, at) : email;
        local = local.replaceAll("[._-]+", " ").trim();
        return local.isEmpty() ? "Seller" : local;
    }

    public AuthFlowResponse verifyOtp(OtpVerifyRequest request, String ip, String userAgent) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        class VerifyHold {
            OtpService.IssuedOtp nextOtp;
            AuthResponse session;
        }
        VerifyHold hold = new VerifyHold();
        tx.executeWithoutResult(status -> {
            OtpChallenge challenge = otpService.consume(request.challengeId(), request.otp());
            User user = challenge.getUser();
            if (user.getStatus() == User.UserStatus.DISABLED) {
                throw ApiException.forbidden(
                        "This account was deactivated. Sign-in is locked. You can create a new account with this email only after permanent deletion (about 15 days after deactivation).");
            }

            OtpChallenge.Channel channel = challenge.getChannel() == null
                    ? OtpChallenge.Channel.EMAIL
                    : challenge.getChannel();
            String challengeIp = challenge.getIpAddress() == null ? ip : challenge.getIpAddress();
            String challengeUa = challenge.getUserAgent() == null ? userAgent : challenge.getUserAgent();

            if (challenge.getPurpose() == OtpChallenge.Purpose.REGISTER
                    && channel == OtpChallenge.Channel.EMAIL) {
                user.setEmailVerified(true);
                auditService.log(user, "OTP_VERIFIED", "USER", user.getUuid().toString(), ip,
                        Map.of("purpose", "REGISTER", "channel", "EMAIL", "step", "email"));
                if (StringUtils.hasText(challenge.getMobile()) && !user.isMobileVerified()) {
                    OtpChallenge.Channel mobileChannel = parseNextMobileChannel(challenge.getDeviceName());
                    mobileChannel = mobileVerificationService.resolveRegisterMobileChannel(mobileChannel.name());
                    if (mobileChannel == OtpChallenge.Channel.SMS
                            || mobileChannel == OtpChallenge.Channel.WHATSAPP) {
                        hold.nextOtp = otpService.createChallenge(
                                user,
                                OtpChallenge.Purpose.REGISTER,
                                mobileChannel,
                                challenge.getMobile(),
                                challenge.isRememberDevice(),
                                "Registration|mobileStep",
                                challengeIp,
                                challengeUa);
                        return;
                    }
                }
                user.setStatus(User.UserStatus.ACTIVE);
                referralService.unlockRewardIfVerified(user);
                hold.session = issueTokens(user, challenge.isRememberDevice(), "Registration", challengeIp, challengeUa);
                return;
            }

            if (challenge.getPurpose() == OtpChallenge.Purpose.REGISTER
                    && (channel == OtpChallenge.Channel.SMS || channel == OtpChallenge.Channel.WHATSAPP)) {
                if (StringUtils.hasText(challenge.getMobile())) {
                    user.setMobile(MobileNumbers.requireMobile(challenge.getMobile()));
                }
                user.setMobileVerified(true);
                user.setStatus(User.UserStatus.ACTIVE);
                referralService.unlockRewardIfVerified(user);
                auditService.log(user, "OTP_VERIFIED", "USER", user.getUuid().toString(), ip,
                        Map.of("purpose", "REGISTER", "channel", channel.name(), "step", "mobile"));
                hold.session = issueTokens(user, challenge.isRememberDevice(), "Registration", challengeIp, challengeUa);
                return;
            }

            user.setStatus(User.UserStatus.ACTIVE);
            user.setEmailVerified(true);
            if (channel == OtpChallenge.Channel.SMS || channel == OtpChallenge.Channel.WHATSAPP) {
                if (StringUtils.hasText(challenge.getMobile())) {
                    user.setMobile(MobileNumbers.requireMobile(challenge.getMobile()));
                }
                user.setMobileVerified(true);
            }
            referralService.unlockRewardIfVerified(user);
            auditService.log(user, "OTP_VERIFIED", "USER", user.getUuid().toString(), ip,
                    Map.of("purpose", challenge.getPurpose().name(), "channel", channel.name()));
            String device = StringUtils.hasText(challenge.getDeviceName()) ? challenge.getDeviceName() : userAgent;
            hold.session = issueTokens(user, challenge.isRememberDevice(), device, challengeIp, challengeUa);
        });

        if (hold.nextOtp != null) {
            String deliveryFail = null;
            try {
                otpService.deliver(hold.nextOtp);
            } catch (ApiException ex) {
                deliveryFail = ex.getMessage();
                log.warn("Register mobile OTP deliver failed after email verify: {}", deliveryFail);
            }
            var base = mobileVerificationService.toView(hold.nextOtp);
            if (deliveryFail != null) {
                return AuthFlowResponse.otp(new AuthFlowResponse.OtpChallengeView(
                        base.challengeId(),
                        base.maskedEmail(),
                        base.otpExpiresInSeconds(),
                        base.resendAfterSeconds(),
                        base.purpose(),
                        base.channel(),
                        base.maskedDestination(),
                        "Mobile code not delivered yet — " + deliveryFail + " Tap Resend."));
            }
            return AuthFlowResponse.otp(base);
        }
        return AuthFlowResponse.session(hold.session);
    }

    private static OtpChallenge.Channel parseNextMobileChannel(String deviceName) {
        // Default WhatsApp — SMS DLT often accepts without delivering to handset.
        if (!StringUtils.hasText(deviceName)) {
            return OtpChallenge.Channel.WHATSAPP;
        }
        String marker = "nextMobile=";
        int idx = deviceName.indexOf(marker);
        if (idx < 0) {
            return OtpChallenge.Channel.WHATSAPP;
        }
        String raw = deviceName.substring(idx + marker.length()).trim();
        int end = raw.indexOf('|');
        if (end > 0) {
            raw = raw.substring(0, end);
        }
        try {
            OtpChallenge.Channel channel = OtpChallenge.Channel.valueOf(raw.toUpperCase());
            if (channel == OtpChallenge.Channel.EMAIL) {
                return OtpChallenge.Channel.WHATSAPP;
            }
            return channel;
        } catch (RuntimeException ex) {
            return OtpChallenge.Channel.WHATSAPP;
        }
    }

    @Transactional
    public AuthFlowResponse.OtpChallengeView resendOtp(OtpResendRequest request) {
        return mobileVerificationService.toView(otpService.resendIssued(request.challengeId()));
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        String oldHash = TokenHasher.sha256(refreshToken);
        UserSession session = sessionRepository.findByRefreshTokenHash(oldHash).orElse(null);
        if (session == null) {
            // Race-safe reuse: another request already rotated this refresh token moments ago.
            String reused = sessionCacheService.getRefreshGrace(oldHash).orElse(null);
            if (reused != null) {
                String reusedHash = TokenHasher.sha256(reused);
                UserSession active = sessionRepository.findByRefreshTokenHash(reusedHash)
                        .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
                if (!active.isActive()) {
                    throw ApiException.unauthorized("Refresh token expired or revoked");
                }
                return tokensFor(active.getUser(), reused, active.getExpiresAt());
            }
            throw ApiException.unauthorized("Invalid refresh token");
        }
        if (!session.isActive()) {
            sessionCacheService.evict(oldHash);
            throw ApiException.unauthorized("Refresh token expired or revoked");
        }
        // Rotate refresh token (company-standard: one-time use of each refresh value).
        String newRefresh = TokenHasher.randomToken(48);
        String newHash = TokenHasher.sha256(newRefresh);
        session.setRefreshTokenHash(newHash);
        session.setLastUsedAt(Instant.now());
        sessionCacheService.evict(oldHash);
        sessionCacheService.put(newHash, session.getId(), session.getUser().getId(), session.getExpiresAt());
        sessionCacheService.putRefreshGrace(oldHash, newRefresh, Duration.ofSeconds(60));
        return tokensFor(session.getUser(), newRefresh, session.getExpiresAt());
    }

    @Transactional
    public void logout(String refreshToken) {
        String hash = TokenHasher.sha256(refreshToken);
        sessionRepository.findByRefreshTokenHash(hash).ifPresent(session -> {
            session.setRevoked(true);
            sessionCacheService.evict(hash);
            auditService.log(session.getUser(), "LOGOUT", "SESSION", session.getUuid().toString(), session.getIpAddress(), Map.of());
        });
    }

    @Transactional
    public void verifyEmail(String token) {
        EmailVerificationToken stored = emailTokenRepository.findByTokenHash(TokenHasher.sha256(token))
                .orElseThrow(() -> ApiException.badRequest("Invalid verification token"));
        if (stored.getUsedAt() != null || stored.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("Verification token expired");
        }
        stored.setUsedAt(Instant.now());
        stored.getUser().setEmailVerified(true);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request, String ip) {
        String email = request.email() == null ? "" : request.email().trim();
        if (!StringUtils.hasText(email)) {
            return;
        }
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> sendPasswordReset(user, ip));
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (StringUtils.hasText(request.confirmPassword()) && !request.password().equals(request.confirmPassword())) {
            throw ApiException.badRequest("Password and confirm password do not match");
        }
        PasswordResetToken stored = passwordTokenRepository.findByTokenHash(TokenHasher.sha256(request.token()))
                .orElseThrow(() -> ApiException.badRequest("Invalid reset token"));
        if (stored.getUsedAt() != null || stored.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("Reset token expired");
        }
        stored.setUsedAt(Instant.now());
        stored.getUser().setPasswordHash(passwordEncoder.encode(request.password()));
        sessionRepository.revokeAllForUser(stored.getUser().getId());
        auditService.log(stored.getUser(), "PASSWORD_RESET", "USER", stored.getUser().getUuid().toString(), null, Map.of());
    }

    @Transactional
    public void logoutOtherDevices(Long userId, String currentRefreshToken) {
        String currentHash = currentRefreshToken == null ? "" : TokenHasher.sha256(currentRefreshToken);
        sessionRepository.findByUserIdAndRevokedFalse(userId).forEach(session -> {
            if (!session.getRefreshTokenHash().equals(currentHash)) {
                session.setRevoked(true);
            }
        });
    }

    private void sendPasswordReset(User user, String ip) {
        if (user.getStatus() == User.UserStatus.DISABLED) {
            return;
        }
        passwordTokenRepository.invalidateUnusedForUser(user.getId());
        String token = TokenHasher.randomToken(32);
        passwordTokenRepository.save(PasswordResetToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(token))
                .expiresAt(Instant.now().plus(2, ChronoUnit.HOURS))
                .build());
        String resetLink = properties.cors().publicAppOrigin() + "/reset-password?token=" + token;
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("name", user.getName() == null ? "there" : user.getName());
        vars.put("username", user.getUsername() == null ? user.getName() : user.getUsername());
        vars.put("email", user.getEmail());
        vars.put("appName", "Catalog Studio");
        vars.put("resetLink", resetLink);
        vars.put("expiresMinutes", "120");
        boolean sent = templatedEmailService.send("password-reset", user.getEmail(), vars);
        if (!sent) {
            if (!properties.mail().enabled()) {
                log.warn("Mail disabled; password reset email skipped for {}", user.getEmail());
            } else {
                log.error("Password reset email was not delivered to {} via {}", user.getEmail(),
                        properties.mail().resolvedHost());
            }
            if (properties.otp().logCode()) {
                log.info("Password reset token for {} is {}", user.getEmail(), token);
            }
        } else {
            log.info("Password reset email queued for {}", user.getEmail());
        }
        auditService.log(user, "PASSWORD_RESET_REQUESTED", "USER", user.getUuid().toString(), ip, Map.of());
    }

    private void assignPlan(User user, String referralCode) {
        Integer referralTrialDays = referralService.recordSignupReferral(
                user, referralCode, user.isEmailVerified());
        subscriptionAccessService.assignSignupPlan(user, referralTrialDays);
    }

    private User findByLogin(String identifier) {
        return userRepository.findByEmailIgnoreCase(identifier.trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
    }

    private AuthResponse issueTokens(User user, boolean remember, String deviceName, String ip, String userAgent) {
        String refresh = TokenHasher.randomToken(48);
        String hash = TokenHasher.sha256(refresh);
        Instant expires = Instant.now().plus(properties.jwt().refreshTokenDays(), ChronoUnit.DAYS);
        UserSession session = sessionRepository.save(UserSession.builder()
                .user(user)
                .refreshTokenHash(hash)
                .deviceName(deviceName)
                .ipAddress(ip)
                .userAgent(userAgent)
                .trustedDevice(remember)
                .revoked(false)
                .expiresAt(expires)
                .lastUsedAt(Instant.now())
                .build());
        sessionCacheService.put(hash, session.getId(), user.getId(), expires);
        return tokensFor(user, refresh, expires);
    }

    private AuthResponse tokensFor(User user, String refreshToken, Instant refreshExpires) {
        subscriptionAccessService.ensureTrialOnLogin(user);
        AuthUser principal = AuthUser.from(user);
        String access = jwtService.createAccessToken(principal);
        String businessName = businessRepository.findByUserId(user.getId())
                .map(Business::getBusinessName)
                .orElse(null);
        SubscriptionStatusResponse subscription = subscriptionAccessService.statusOf(user);
        return new AuthResponse(
                access,
                refreshToken,
                "Bearer",
                properties.jwt().accessTokenMinutes() * 60,
                new AuthResponse.UserSummary(
                        user.getUuid(),
                        user.getName(),
                        user.getEmail(),
                        user.getRole().name(),
                        user.isEmailVerified(),
                        businessName,
                        subscription.plan(),
                        subscription.effectiveStatus(),
                        subscription.accessEntitled(),
                        subscription.requiresRecharge(),
                        subscription.endDate(),
                        subscription.daysRemaining(),
                        user.getPreferredLocale() == null || user.getPreferredLocale().isBlank()
                                ? "en"
                                : com.catalogstudio.user.SupportedLocales.normalize(user.getPreferredLocale()),
                        featureAccessService.enabledKeys(user),
                        user.getMobile(),
                        user.isMobileVerified()
                )
        );
    }
}
