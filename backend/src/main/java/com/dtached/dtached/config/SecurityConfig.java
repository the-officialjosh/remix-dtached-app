package com.dtached.dtached.config;

import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.RateLimitFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CorsConfigurationSource corsConfigurationSource;
    private final JwtAuthFilter jwtAuthFilter;
    private final RateLimitFilter rateLimitFilter;
    private final Environment environment;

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
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/leaderboard/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/teams/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/games/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/media/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/players/register").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/players/free-agents").permitAll()

                    // Admin endpoints — ADMIN only
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")

                    // Coach application endpoints
                    .requestMatchers(HttpMethod.POST, "/api/coach-applications/public").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/coach-applications").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/coach-applications/me").authenticated()

                    // Coach/Team Manager endpoints
                    .requestMatchers("/api/free-agents/**").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/my/team").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/my/team/**").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.PUT, "/api/my/team").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.PUT, "/api/my/team/**").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.DELETE, "/api/my/team/staff/**").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.POST, "/api/team-requests/**").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.POST, "/api/players/confirm-jersey").hasAnyRole("COACH", "TEAM_MANAGER")

                    // Team tag join + multi-team (any authenticated user)
                    .requestMatchers(HttpMethod.POST, "/api/teams/join-by-tag").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/my/teams").authenticated()

                    // Notifications (any authenticated user)
                    .requestMatchers("/api/notifications/**").authenticated()

                    // Staff endpoints
                    .requestMatchers("/api/staff/**").hasAnyRole("ADMIN", "STAFF", "COACH", "TEAM_MANAGER")

                    // Invite endpoints
                    .requestMatchers(HttpMethod.POST, "/api/teams/*/invite").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/teams/*/invites").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/invites/*/accept").authenticated()

                    // Team needs
                    .requestMatchers(HttpMethod.PUT, "/api/teams/*/invites/*/revoke").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.GET, "/api/teams/*/needs").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/teams/*/needs").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.DELETE, "/api/team-needs/**").hasAnyRole("COACH", "TEAM_MANAGER", "ADMIN")

                    // Player verify
                    .requestMatchers(HttpMethod.POST, "/api/players/verify").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/players/me/free-agent").hasRole("PLAYER")

                    // Matching — interest endpoints
                    .requestMatchers(HttpMethod.POST, "/api/interests/team/*/player/*").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.POST, "/api/interests/player/team/*").hasRole("PLAYER")
                    .requestMatchers(HttpMethod.GET, "/api/interests/my").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/interests/team/*").hasAnyRole("COACH", "TEAM_MANAGER")

                    // Uploads & File serving
                    .requestMatchers(HttpMethod.POST, "/api/uploads/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/files/**").permitAll()

                    // Payments
                    .requestMatchers(HttpMethod.POST, "/api/payments/webhook").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/payments/tiers").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/settings/features").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/payments/checkout/**").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/payments/my").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/payments/admin/**").hasRole("ADMIN")

                    // Transfers
                    .requestMatchers(HttpMethod.POST, "/api/transfers").hasRole("PLAYER")

                    // Events — public + admin/coach
                    .requestMatchers(HttpMethod.GET, "/api/events/published").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/events/my-registrations").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/events/team/*/registrations").hasAnyRole("ADMIN", "COACH", "TEAM_MANAGER")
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
                    .requestMatchers(HttpMethod.POST, "/api/events/*/register").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.PUT, "/api/events/*/register").hasAnyRole("COACH", "TEAM_MANAGER")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/register/player").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/events/registrations/*/status").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/events/player-registrations/*/status").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/events/*/fields").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/events/fields/*").hasRole("ADMIN")

                    // Swagger / OpenAPI — admin only in production
                    .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").hasRole("ADMIN")

                    // Actuator — only health endpoint is public
                    .requestMatchers("/actuator/health").permitAll()
                    .requestMatchers("/actuator/**").hasRole("ADMIN");

                // H2 Console — dev profile only
                if (Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
                    auth.requestMatchers("/h2-console/**").permitAll();
                }

                // Everything else requires auth
                auth.anyRequest().authenticated();
            })
            // Both custom filters go before Spring's UsernamePasswordAuthenticationFilter.
            // addFilterBefore anchor must be a registered Spring Security filter class.
            // Order: RateLimitFilter → JwtAuthFilter → UsernamePasswordAuthenticationFilter
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class);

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

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
