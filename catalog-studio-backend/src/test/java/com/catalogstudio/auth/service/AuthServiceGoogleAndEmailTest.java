package com.catalogstudio.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.catalogstudio.access.service.FeatureAccessService;
import com.catalogstudio.audit.service.AuditService;
import com.catalogstudio.auth.dto.AuthFlowResponse;
import com.catalogstudio.auth.dto.GoogleLoginRequest;
import com.catalogstudio.auth.dto.LoginRequest;
import com.catalogstudio.auth.dto.RegisterRequest;
import com.catalogstudio.auth.entity.UserSession;
import com.catalogstudio.auth.repository.EmailVerificationTokenRepository;
import com.catalogstudio.auth.repository.PasswordResetTokenRepository;
import com.catalogstudio.auth.repository.UserSessionRepository;
import com.catalogstudio.business.entity.Business;
import com.catalogstudio.business.repository.BusinessRepository;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.otp.entity.OtpChallenge;
import com.catalogstudio.otp.service.OtpService;
import com.catalogstudio.referral.service.ReferralService;
import com.catalogstudio.security.JwtService;
import com.catalogstudio.subscription.dto.SubscriptionStatusResponse;
import com.catalogstudio.subscription.service.SubscriptionAccessService;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import com.catalogstudio.user.service.MobileVerificationService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class AuthServiceGoogleAndEmailTest {

    private UserRepository userRepository;
    private BusinessRepository businessRepository;
    private UserSessionRepository sessionRepository;
    private EmailVerificationTokenRepository emailTokenRepository;
    private PasswordResetTokenRepository passwordTokenRepository;
    private ReferralService referralService;
    private SubscriptionAccessService subscriptionAccessService;
    private JwtService jwtService;
    private AuditService auditService;
    private OtpService otpService;
    private MobileVerificationService mobileVerificationService;
    private TemplatedEmailService templatedEmailService;
    private FeatureAccessService featureAccessService;
    private SessionCacheService sessionCacheService;
    private PlatformTransactionManager transactionManager;
    private GoogleTokenVerifier googleTokenVerifier;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        businessRepository = mock(BusinessRepository.class);
        sessionRepository = mock(UserSessionRepository.class);
        emailTokenRepository = mock(EmailVerificationTokenRepository.class);
        passwordTokenRepository = mock(PasswordResetTokenRepository.class);
        referralService = mock(ReferralService.class);
        subscriptionAccessService = mock(SubscriptionAccessService.class);
        auditService = mock(AuditService.class);
        otpService = mock(OtpService.class);
        mobileVerificationService = mock(MobileVerificationService.class);
        templatedEmailService = mock(TemplatedEmailService.class);
        featureAccessService = mock(FeatureAccessService.class);
        sessionCacheService = mock(SessionCacheService.class);
        transactionManager = mock(PlatformTransactionManager.class);
        googleTokenVerifier = mock(GoogleTokenVerifier.class);

        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(businessRepository.save(any(Business.class))).thenAnswer(inv -> inv.getArgument(0));
        when(businessRepository.findByUserId(any())).thenReturn(Optional.empty());
        when(sessionRepository.save(any(UserSession.class))).thenAnswer(inv -> {
            UserSession s = inv.getArgument(0);
            s.setId(1L);
            s.setUuid(UUID.randomUUID());
            return s;
        });
        when(featureAccessService.enabledKeys(any())).thenReturn(List.of("dashboard"));
        when(mobileVerificationService.resolveRegisterMobileChannel(any())).thenReturn(OtpChallenge.Channel.WHATSAPP);
        when(subscriptionAccessService.statusOf(any(User.class))).thenReturn(
                new SubscriptionStatusResponse(
                        "TRIAL", "ACTIVE", "ACTIVE",
                        LocalDate.now().toString(), LocalDate.now().plusDays(14).toString(),
                        true, false, false, true, 14L, null, null, 14, null, null, null, null, true));

        CatalogStudioProperties props = new CatalogStudioProperties(
                new CatalogStudioProperties.Jwt("test-jwt-secret-key-at-least-32-chars-long-1234", 60, 30),
                new CatalogStudioProperties.Cors(List.of("http://localhost:5173")),
                null, null, null, null, null, null,
                new CatalogStudioProperties.Otp(false, 6, 10, 5, 60, false),
                new CatalogStudioProperties.Google("", "google-client-id-123.apps.googleusercontent.com"),
                null, null, null, null, null, null, null, null, null);
        jwtService = new JwtService(props);

        authService = new AuthService(
                userRepository,
                businessRepository,
                sessionRepository,
                emailTokenRepository,
                passwordTokenRepository,
                referralService,
                subscriptionAccessService,
                new BCryptPasswordEncoder(4),
                jwtService,
                props,
                auditService,
                otpService,
                mobileVerificationService,
                templatedEmailService,
                featureAccessService,
                sessionCacheService,
                transactionManager,
                googleTokenVerifier);
    }

    @Test
    void registerWithoutUsernameSucceedsAndDerivesDisplayName() {
        when(userRepository.findByEmailIgnoreCase("new.seller@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            u.setUuid(UUID.randomUUID());
            return u;
        });

        RegisterRequest req = new RegisterRequest(
                null, null, null,
                "new.seller@gmail.com", "new.seller@gmail.com",
                "9560111849", "WHATSAPP",
                null,
                "password123", "password123",
                true);

        AuthFlowResponse flow = authService.register(req, "127.0.0.1", "JUnit");

        assertThat(flow.otpRequired()).isFalse();
        assertThat(flow.session()).isNotNull();
        assertThat(flow.session().user().email()).isEqualTo("new.seller@gmail.com");
        assertThat(flow.session().user().name()).isEqualTo("new seller");
    }

    @Test
    void googleLoginRequiresExistingAccount() {
        when(googleTokenVerifier.verify("valid-id-token", "google-client-id-123.apps.googleusercontent.com"))
                .thenReturn(new GoogleTokenVerifier.VerifiedGoogleUser(
                        "sub-999", "shikha@gmail.com", true, "Shikha Mishra"));
        when(userRepository.findByGoogleSub("sub-999")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("shikha@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.loginWithGoogle(
                new GoogleLoginRequest("valid-id-token", true, "Chrome", null),
                "127.0.0.1", "Chrome"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Create your seller account first")
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo("GOOGLE_NEEDS_ACCOUNT");
    }

    @Test
    void googleLoginSignsInExistingActiveAccount() {
        User existing = User.builder()
                .id(99L)
                .uuid(UUID.randomUUID())
                .name("Shikha Mishra")
                .email("shikha@gmail.com")
                .passwordHash("hash")
                .authProvider("LOCAL")
                .role(User.Role.SELLER)
                .status(User.UserStatus.ACTIVE)
                .emailVerified(true)
                .mobileVerified(true)
                .mobile("919560111849")
                .build();
        when(googleTokenVerifier.verify("valid-id-token", "google-client-id-123.apps.googleusercontent.com"))
                .thenReturn(new GoogleTokenVerifier.VerifiedGoogleUser(
                        "sub-999", "shikha@gmail.com", true, "Shikha Mishra"));
        when(userRepository.findByGoogleSub("sub-999")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("shikha@gmail.com")).thenReturn(Optional.of(existing));

        AuthFlowResponse flow = authService.loginWithGoogle(
                new GoogleLoginRequest("valid-id-token", true, "Chrome", null),
                "127.0.0.1", "Chrome");

        assertThat(flow.otpRequired()).isFalse();
        assertThat(flow.session()).isNotNull();
        assertThat(flow.session().user().email()).isEqualTo("shikha@gmail.com");
        assertThat(existing.getGoogleSub()).isEqualTo("sub-999");
    }

    @Test
    void googleLoginRejectsPendingRegistration() {
        User pending = User.builder()
                .id(77L)
                .uuid(UUID.randomUUID())
                .name("Pending Seller")
                .email("pending@gmail.com")
                .passwordHash("hash")
                .authProvider("LOCAL")
                .role(User.Role.SELLER)
                .status(User.UserStatus.PENDING)
                .emailVerified(false)
                .mobile("919560111849")
                .build();
        when(googleTokenVerifier.verify("valid-id-token", "google-client-id-123.apps.googleusercontent.com"))
                .thenReturn(new GoogleTokenVerifier.VerifiedGoogleUser(
                        "sub-pending", "pending@gmail.com", true, "Pending Seller"));
        when(userRepository.findByGoogleSub("sub-pending")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("pending@gmail.com")).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> authService.loginWithGoogle(
                new GoogleLoginRequest("valid-id-token", true, "Chrome", null),
                "127.0.0.1", "Chrome"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Finish creating your Catalog Studio account first")
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo("GOOGLE_COMPLETE_REGISTRATION");
    }

    @Test
    void emailPasswordLoginRejectsGoogleOnlyAccountCleanly() {
        User googleOnly = User.builder()
                .id(101L)
                .uuid(UUID.randomUUID())
                .name("Shikha")
                .email("shikha@gmail.com")
                .passwordHash(null)
                .googleSub("sub-999")
                .authProvider("GOOGLE")
                .role(User.Role.SELLER)
                .status(User.UserStatus.ACTIVE)
                .emailVerified(true)
                .build();
        when(userRepository.findByEmailIgnoreCase(anyString())).thenReturn(Optional.of(googleOnly));

        assertThatThrownBy(() -> authService.login(
                new LoginRequest(null, null, "shikha@gmail.com", "anypass123", false, "Chrome", null),
                "127.0.0.1", "Chrome"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Google Sign-In");
    }
}
