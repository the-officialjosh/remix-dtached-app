package com.dtached.smoke;

import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.validator.GoogleOAuthTokenVerifier;
import com.dtached.auth.application.listener.LockoutEventListener;
import com.dtached.auth.application.listener.LoginTrackingListener;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.jwt.TokenVersionCheckFilter;
import com.dtached.auth.infrastructure.security.OAuthAuthenticationProvider;
import com.dtached.auth.infrastructure.security.PasswordAuthenticationProvider;
import com.dtached.auth.infrastructure.security.TotpAuthenticationProvider;
import com.dtached.auth.infrastructure.security.WebAuthnAuthenticationProvider;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.registration.application.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context-load smoke test (#347).
 *
 * <p>Catches the Spring Boot 4 / Spring 7 "ambiguous constructor" bug class on
 * the PR branch before production: beans with more than one public constructor
 * must carry {@code @Autowired} on the one Spring should pick, or the context
 * fails to refresh at runtime. Two hotfixes (#373, #381) were merged after
 * Railway crashed on exactly this pattern; this test makes the failure mode
 * CI-visible.
 *
 * <p>Uses the dedicated {@code smoke} profile (see
 * {@code application-smoke.yml}) which disables Flyway and lets Hibernate
 * build the schema directly from entities. The contract verified here is
 * bean wiring, not migration semantics.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class ApplicationContextSmokeTest {

    @Autowired private AuthenticationFacade authenticationFacade;
    @Autowired private AuthenticationManager authenticationManager;
    @Autowired private PasswordAuthenticationProvider passwordAuthenticationProvider;
    @Autowired private OAuthAuthenticationProvider oauthAuthenticationProvider;
    @Autowired private TotpAuthenticationProvider totpAuthenticationProvider;
    @Autowired private WebAuthnAuthenticationProvider webAuthnAuthenticationProvider;
    @Autowired private DtachedJwtEncoder dtachedJwtEncoder;
    @Autowired private JwtDecoder jwtDecoder;
    @Autowired private JwtEncoder jwtEncoder;
    @Autowired private TokenVersionCheckFilter tokenVersionCheckFilter;
    @Autowired private LockoutEventListener lockoutEventListener;
    @Autowired private LoginTrackingListener loginTrackingListener;
    @Autowired private GoogleOAuthTokenVerifier googleOAuthTokenVerifier;
    @Autowired private RegistrationService registrationService;
    @Autowired private PaymentService paymentService;
    @Autowired private TeamProvisioningFacade teamProvisioningFacade;

    @Test
    void contextLoadsAndCoreBeansAreWired() {
        assertThat(authenticationFacade).isNotNull();
        assertThat(authenticationManager).isNotNull();
        assertThat(passwordAuthenticationProvider).isNotNull();
        assertThat(oauthAuthenticationProvider).isNotNull();
        assertThat(totpAuthenticationProvider).isNotNull();
        assertThat(webAuthnAuthenticationProvider).isNotNull();
        assertThat(dtachedJwtEncoder).isNotNull();
        assertThat(jwtDecoder).isNotNull();
        assertThat(jwtEncoder).isNotNull();
        assertThat(tokenVersionCheckFilter).isNotNull();
        assertThat(lockoutEventListener).isNotNull();
        assertThat(loginTrackingListener).isNotNull();
        assertThat(googleOAuthTokenVerifier).isNotNull();
        assertThat(registrationService).isNotNull();
        assertThat(paymentService).isNotNull();
        assertThat(teamProvisioningFacade).isNotNull();
    }
}
