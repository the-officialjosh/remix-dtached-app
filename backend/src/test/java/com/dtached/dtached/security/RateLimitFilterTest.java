package com.dtached.dtached.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private RateLimitFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new RateLimitFilter();
        chain = mock(FilterChain.class);
    }

    // ─── Non-rate-limited requests pass through ───

    @Test
    void shouldPassNonRateLimitedEndpoint() throws Exception {
        var req = post("/api/teams");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);
        verify(chain).doFilter(req, resp);
    }

    @Test
    void shouldPassGetRequests() throws Exception {
        var req = new MockHttpServletRequest("GET", "/api/auth/login");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);
        verify(chain).doFilter(req, resp);
    }

    // ─── Login rate limiting (5 per 60s) ───

    @Test
    void shouldAllowFirstFiveLoginAttempts() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.setRemoteAddr("10.0.0.2");
            var resp = new MockHttpServletResponse();
            filter.doFilterInternal(req, resp, chain);
            assertThat(resp.getStatus()).isEqualTo(200);
        }
        verify(chain, times(5)).doFilter(any(), any());
    }

    @Test
    void shouldBlockSixthLoginAttempt() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.setRemoteAddr("10.0.0.3");
            var resp = new MockHttpServletResponse();
            filter.doFilterInternal(req, resp, chain);
        }

        var req = post("/api/auth/login");
        req.setRemoteAddr("10.0.0.3");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
        assertThat(resp.getHeader("Retry-After")).isNotNull();
    }

    // ─── IP isolation ───

    @Test
    void shouldIsolateDifferentIps() throws Exception {
        // Exhaust IP 10.0.0.5
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.setRemoteAddr("10.0.0.5");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        // Different IP should still be allowed
        var req = post("/api/auth/login");
        req.setRemoteAddr("10.0.0.6");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);
        assertThat(resp.getStatus()).isEqualTo(200);
    }

    // ─── X-Forwarded-For support ───

    @Test
    void shouldUseXForwardedForHeader() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.addHeader("X-Forwarded-For", "203.0.113.1, 10.0.0.1");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/login");
        req.addHeader("X-Forwarded-For", "203.0.113.1");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    // ─── 2FA endpoint (3 per 60s) ───

    @Test
    void shouldBlockAfterThreeAttemptsOn2fa() throws Exception {
        for (int i = 0; i < 3; i++) {
            var req = post("/api/auth/2fa/authenticate");
            req.setRemoteAddr("10.0.0.4");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/2fa/authenticate");
        req.setRemoteAddr("10.0.0.4");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    // ─── Forgot-password endpoint (3 per 60s) ───

    @Test
    void shouldBlockForgotPasswordAfterThreeAttempts() throws Exception {
        for (int i = 0; i < 3; i++) {
            var req = post("/api/auth/forgot-password");
            req.setRemoteAddr("10.0.0.7");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/forgot-password");
        req.setRemoteAddr("10.0.0.7");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    // ─── Helper ───

    private MockHttpServletRequest post(String path) {
        return new MockHttpServletRequest("POST", path);
    }
}
