package com.dtached.config;

import com.dtached.auth.infrastructure.jwt.LastActiveAtFilter;
import com.dtached.auth.infrastructure.jwt.TokenVersionCheckFilter;
import com.dtached.config.RateLimitFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Central Spring Security configuration.
 *
 * <p>RFC E complete: bearer-token auth runs through Spring Security's
 * oauth2 resource server (via {@link BearerTokenAuthenticationFilter} +
 * {@link JwtDecoder}), with {@link TokenVersionCheckFilter} anchored after
 * it for revocation checks. {@link RateLimitFilter} runs before the bearer
 * decoder to avoid wasting JWT-parsing cycles on flooded traffic.
 *
 * <p>There is no longer a "legacy filter" rollback path — the
 * {@code app.auth.spring-security-enabled} flag was deleted along with
 * {@code JwtAuthFilter} once Phase 1/2/3 stabilised.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CorsConfigurationSource corsConfigurationSource;
    private final RateLimitFilter rateLimitFilter;
    private final Environment environment;
    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final TokenVersionCheckFilter tokenVersionCheckFilter;
    private final LastActiveAtFilter lastActiveAtFilter;
    private final List<AuthenticationProvider> authenticationProviders;

    /**
     * Prevent Spring Boot from auto-registering RateLimitFilter as a standalone servlet filter.
     * It must ONLY run inside the Spring Security filter chain (via addFilterBefore).
     */
    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .authorizeHttpRequests(auth -> {
                // Allow CORS preflight requests through (OPTIONS must pass before CORS filter responds)
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // Public endpoints
                    .requestMatchers(HttpMethod.POST, "/api/auth/change-password").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/force-reset-password").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/revoke-sessions").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/auth/sessions").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/auth/sessions/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/select-role").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/resend-confirmation").authenticated()
                    .requestMatchers(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/api/auth/confirm",
                        "/api/auth/confirm-email",
                        "/api/auth/forgot-password",
                        "/api/auth/reset-password",
                        "/api/auth/refresh",
                        "/api/auth/logout",
                        "/api/auth/oauth/**",
                        "/api/auth/webauthn/login/**",
                        "/api/auth/2fa/authenticate",
                        "/api/auth/passkey/login/**"
                    ).permitAll();

                // 2FA & Passkeys — authenticated user operations
                auth.requestMatchers(HttpMethod.POST, "/api/auth/2fa/setup").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/2fa/verify").authenticated()
                    .requestMatchers(HttpMethod.DELETE, "/api/auth/2fa").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/auth/2fa/status").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/auth/passkey/register/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/auth/passkey/list").authenticated()
                    .requestMatchers(HttpMethod.DELETE, "/api/auth/passkey/*").authenticated();

                // Public GET endpoints
                auth.requestMatchers(HttpMethod.GET, "/api/leaderboard").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/leaderboard/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/teams").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/teams/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/players").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/players/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/games").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/games/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/media").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/media/gallery").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/free-agents").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/free-agents/**").permitAll()
                    // Livestreams — public reads (issue #800)
                    .requestMatchers(HttpMethod.GET, "/api/livestreams/**").permitAll()
                    // Checkin verify — public pre-flight for QR scan (issue #779)
                    .requestMatchers(HttpMethod.GET, "/api/checkin/verify").permitAll();

                // Contact form / coach applications — public POST
                auth.requestMatchers(HttpMethod.POST, "/api/contact/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/coach-applications/public").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/coach-applications").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/coach-applications/me").authenticated();

                // Admin endpoints (also protected by @PreAuthorize at controller level)
                auth.requestMatchers("/api/admin/email/**").hasRole("ADMIN")
                    .requestMatchers("/api/admin/media/**").hasRole("ADMIN")
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")
                    // Versioned admin namespace — controllers under /api/v1/admin/**
                    // (e.g. profile-reviews from PR #790) need the same role gate
                    // as /api/admin/**, otherwise they fall through to
                    // anyRequest().authenticated() and rely solely on
                    // @PreAuthorize, which is harder to audit and inconsistent
                    // with the rest of the admin surface.
                    .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                    .requestMatchers("/api/audit/**").hasRole("ADMIN");

                // Coach endpoints (TEAM_MANAGER folded into COACH by V85 / #838)
                auth.requestMatchers(HttpMethod.GET, "/api/my/team").hasRole("COACH")
                    .requestMatchers(HttpMethod.GET, "/api/my/team/**").hasRole("COACH")
                    .requestMatchers(HttpMethod.PUT, "/api/my/team").hasRole("COACH")
                    .requestMatchers(HttpMethod.PUT, "/api/my/team/**").hasRole("COACH")
                    .requestMatchers(HttpMethod.DELETE, "/api/my/team/staff/**").hasRole("COACH")
                    .requestMatchers(HttpMethod.POST, "/api/team-requests/**").hasRole("COACH")
                    .requestMatchers(HttpMethod.POST, "/api/players/confirm-jersey").hasRole("COACH")
                    .requestMatchers(HttpMethod.POST, "/api/teams/*/divisions").hasRole("COACH")
                    .requestMatchers(HttpMethod.DELETE, "/api/teams/*/divisions/*").hasRole("COACH");

                // Multi-team (any authenticated user)
                auth.requestMatchers(HttpMethod.GET, "/api/my/teams").authenticated();

                // Notifications (any authenticated user)
                auth.requestMatchers("/api/notifications/**").authenticated();

                // These assignments belong to team coaches. MembershipService checks the team role.
                auth.requestMatchers(HttpMethod.GET, "/api/staff/*/managed-divisions").hasAnyRole("ADMIN", "STAFF", "COACH")
                    .requestMatchers(HttpMethod.PUT, "/api/staff/*/managed-divisions").hasAnyRole("ADMIN", "STAFF", "COACH");

                // Staff endpoints
                auth.requestMatchers("/api/staff/**").hasAnyRole("ADMIN", "STAFF");

                // Invite endpoints
                auth.requestMatchers(HttpMethod.POST, "/api/teams/*/invite").hasRole("COACH")
                    .requestMatchers(HttpMethod.GET, "/api/teams/*/invites").hasRole("COACH")
                    .requestMatchers(HttpMethod.GET, "/api/invites/info/*").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/invites/*/redeem").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/invites/*/accept").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/me/pending-invites").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/invites/*/player-accept").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/invites/*/decline").authenticated();

                // Team needs
                auth.requestMatchers(HttpMethod.PUT, "/api/teams/*/invites/*/revoke").hasRole("COACH")
                    .requestMatchers(HttpMethod.GET, "/api/teams/*/needs").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/teams/*/needs").hasRole("COACH")
                    .requestMatchers(HttpMethod.DELETE, "/api/team-needs/**").hasAnyRole("COACH", "ADMIN");

                // Player verify
                auth.requestMatchers(HttpMethod.POST, "/api/players/verify").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/players/me/free-agent").hasRole("PLAYER")
                    .requestMatchers(HttpMethod.PUT, "/api/players/me/free-agent-visibility").authenticated();

                // Matching — interest endpoints
                auth.requestMatchers(HttpMethod.POST, "/api/interests/team/*/player/*").hasRole("COACH")
                    .requestMatchers(HttpMethod.POST, "/api/interests/player/team/*").hasRole("PLAYER")
                    .requestMatchers(HttpMethod.GET, "/api/interests/my").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/interests/team/*").hasRole("COACH");

                // Uploads & File serving
                auth.requestMatchers(HttpMethod.POST, "/api/uploads/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/files/**").permitAll();

                // DocuSign
                auth.requestMatchers(HttpMethod.POST, "/api/docusign/webhook").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/docusign/sign").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/docusign/status").authenticated();

                // Payments
                auth.requestMatchers(HttpMethod.POST, "/api/payments/webhook").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/payments/tiers").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/settings/features").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/payments/checkout/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/payments/my").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/payments/admin/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/payments/admin/**").hasRole("ADMIN");

                // Transfers
                auth.requestMatchers(HttpMethod.POST, "/api/transfers").hasRole("PLAYER");

                // Events — public + admin/coach
                auth.requestMatchers(HttpMethod.GET, "/api/events/published").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/events/my-registrations").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/events/team/*/registrations").hasAnyRole("ADMIN", "COACH")
                    .requestMatchers(HttpMethod.GET, "/api/events/*/packages").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/events/*").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/events").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/events/*").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/events/*").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/divisions").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/events/divisions/*").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/packages").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/events/packages/*").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/register").hasRole("COACH")
                    .requestMatchers(HttpMethod.PUT, "/api/events/*/register").hasRole("COACH")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/register/player").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/events/registrations/*/status").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/events/player-registrations/*/status").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/fields").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/events/fields/*").hasRole("ADMIN");

                // Swagger / OpenAPI — admin only in production
                auth.requestMatchers("/swagger-ui/**", "/v3/api-docs/**").hasRole("ADMIN");

                // Actuator — only health endpoint is public
                auth.requestMatchers("/actuator/health").permitAll()
                    .requestMatchers("/actuator/**").hasRole("ADMIN");

                // H2 Console — dev profile only
                if (Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
                    auth.requestMatchers("/h2-console/**").permitAll();
                }

                // Everything else requires auth
                auth.anyRequest().authenticated();
            })
            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt
                            .decoder(jwtDecoder)
                            .jwtAuthenticationConverter(jwtAuthenticationConverter))
                    .authenticationEntryPoint(jsonAuthenticationEntryPoint()))
            // Rate limit needs to run before bearer decoding — otherwise we waste JWT-parsing
            // cycles on flooded traffic.
            .addFilterBefore(rateLimitFilter, BearerTokenAuthenticationFilter.class)
            // Revocation check runs AFTER bearer decoding so it has a JwtAuthenticationToken
            // in the SecurityContext to inspect.
            .addFilterAfter(tokenVersionCheckFilter, BearerTokenAuthenticationFilter.class)
            // Presence bookkeeping — runs after version check so revoked tokens don't
            // record activity. Throttled internally; failures are swallowed (#648).
            .addFilterAfter(lastActiveAtFilter, TokenVersionCheckFilter.class);

        // Security headers
        http.headers(headers -> {
            headers.frameOptions(frame -> {
                if (Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
                    frame.sameOrigin(); // H2 console frames
                } else {
                    frame.deny();
                }
            });
            headers.contentTypeOptions(cto -> {}); // X-Content-Type-Options: nosniff
            headers.httpStrictTransportSecurity(hsts -> hsts
                    .maxAgeInSeconds(31536000)
                    .includeSubDomains(true)
            );
            headers.contentSecurityPolicy(csp -> csp
                    .policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; img-src 'self' data: https:; connect-src 'self' https://api.stripe.com")
            );
        });

        return http.build();
    }

    /**
     * JSON authentication entry point — returns a 401 body that matches the
     * shape produced by GlobalExceptionHandler for BadCredentialsException,
     * so the frontend's existing 401 handler keeps working unchanged.
     */
    @Bean
    public AuthenticationEntryPoint jsonAuthenticationEntryPoint() {
        return (request, response, exception) -> {
            response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            String message = exception != null && exception.getMessage() != null
                    ? exception.getMessage() : "Unauthorized";
            String body = "{\"timestamp\":\"" + java.time.LocalDateTime.now() + "\""
                    + ",\"status\":401"
                    + ",\"error\":\"Unauthorized\""
                    + ",\"message\":\"" + escapeJson(message) + "\"}";
            response.getWriter().write(body);
        };
    }

    private static String escapeJson(String s) {
        return s == null ? ""
                : s.replace("\\", "\\\\").replace("\"", "\\\"")
                   .replace("\n", "\\n").replace("\r", "");
    }

    /**
     * AuthenticationManager built from the list of injected
     * {@link AuthenticationProvider} beans. Sets
     * {@code eraseCredentialsAfterAuthentication=false} because the facade's
     * Authenticated-result branch reads the User principal after the manager
     * hands back the token — the default would wipe it.
     */
    @Bean
    public AuthenticationManager authenticationManager() {
        ProviderManager manager = new ProviderManager(authenticationProviders);
        manager.setEraseCredentialsAfterAuthentication(false);
        return manager;
    }
}
