package com.dtached.dtached.config;

import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import com.dtached.dtached.security.RateLimitFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test that verifies the SecurityFilterChain boots correctly.
 *
 * This test would have caught the Spring Security 7.x "does not have a
 * registered order" error that crashed production (2026-03-14).
 *
 * Uses @WebMvcTest to load only the web + security layer — no database,
 * no Flyway, no full app context needed.
 */
@WebMvcTest
@ActiveProfiles("test")
@Import({SecurityConfig.class, JwtAuthFilter.class, RateLimitFilter.class})
class SecurityConfigIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    // Mock out dependencies that SecurityConfig and filters need
    @MockitoBean
    private CorsConfigurationSource corsConfigurationSource;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private UserRepository userRepository;

    // ── Context & Filter Chain ──────────────────────────────────────

    @Test
    @DisplayName("Security filter chain initializes without errors")
    void securityFilterChainLoads() {
        SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);
        assertThat(chain).isNotNull();
    }

    @Test
    @DisplayName("JwtAuthFilter has a registered order (Spring Security 7.x requirement)")
    void jwtAuthFilterHasRegisteredOrder() {
        JwtAuthFilter filter = context.getBean(JwtAuthFilter.class);
        assertThat(filter).isInstanceOf(Ordered.class);
        assertThat(filter.getOrder()).isNotEqualTo(0);
    }

    @Test
    @DisplayName("RateLimitFilter has a registered order (Spring Security 7.x requirement)")
    void rateLimitFilterHasRegisteredOrder() {
        RateLimitFilter filter = context.getBean(RateLimitFilter.class);
        assertThat(filter).isInstanceOf(Ordered.class);
        assertThat(filter.getOrder()).isNotEqualTo(0);
    }

    @Test
    @DisplayName("RateLimitFilter runs before JwtAuthFilter")
    void rateLimitFilterRunsBeforeJwtFilter() {
        RateLimitFilter rateFilter = context.getBean(RateLimitFilter.class);
        JwtAuthFilter jwtFilter = context.getBean(JwtAuthFilter.class);
        assertThat(rateFilter.getOrder()).isLessThan(jwtFilter.getOrder());
    }

    // ── Protected Endpoint Access ───────────────────────────────────

    @Test
    @DisplayName("Admin endpoints reject unauthenticated requests")
    void adminEndpointsRequireAuth() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Unknown endpoints reject unauthenticated requests (anyRequest().authenticated())")
    void unknownEndpointsRequireAuth() throws Exception {
        mockMvc.perform(get("/api/some-random-endpoint"))
                .andExpect(status().isUnauthorized());
    }
}
