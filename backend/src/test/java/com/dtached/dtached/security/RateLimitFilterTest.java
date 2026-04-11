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

    // ─── X-Forwarded-For support (uses LAST IP = trusted proxy hop) ───

    @Test
    void shouldUseLastIpFromXForwardedForHeader() throws Exception {
        // All requests have the same last IP (10.0.0.1) — should share a bucket
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.addHeader("X-Forwarded-For", "203.0.113.99, 10.0.0.1");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/login");
        req.addHeader("X-Forwarded-For", "198.51.100.5, 10.0.0.1");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        // 6th request with same last IP should be rate-limited
        assertThat(resp.getStatus()).isEqualTo(429);
    }

    @Test
    void shouldNotBeSpoofableViaFirstIpInXForwardedFor() throws Exception {
        // Attacker spoofs different first IPs but same proxy (last) IP
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.addHeader("X-Forwarded-For", "spoofed-" + i + ", 172.16.0.1");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/login");
        req.addHeader("X-Forwarded-For", "spoofed-new, 172.16.0.1");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        // Should still be rate-limited because last IP (172.16.0.1) is the same
        assertThat(resp.getStatus()).isEqualTo(429);
    }

    @Test
    void shouldHandleSingleIpInXForwardedFor() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/auth/login");
            req.addHeader("X-Forwarded-For", "192.168.1.100");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/auth/login");
        req.addHeader("X-Forwarded-For", "192.168.1.100");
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

    // ─── Payment/signing endpoints (5 per 60s) ───

    @Test
    void shouldBlockTeamEntryCheckoutAfterFiveAttempts() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/payments/checkout/team-entry");
            req.setRemoteAddr("10.0.0.20");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/payments/checkout/team-entry");
        req.setRemoteAddr("10.0.0.20");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    @Test
    void shouldBlockUpgradePackageCheckoutAfterFiveAttempts() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/payments/checkout/upgrade-package");
            req.setRemoteAddr("10.0.0.21");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/payments/checkout/upgrade-package");
        req.setRemoteAddr("10.0.0.21");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    @Test
    void shouldBlockDocusignSignAfterFiveAttempts() throws Exception {
        for (int i = 0; i < 5; i++) {
            var req = post("/api/docusign/sign");
            req.setRemoteAddr("10.0.0.22");
            filter.doFilterInternal(req, new MockHttpServletResponse(), chain);
        }

        var req = post("/api/docusign/sign");
        req.setRemoteAddr("10.0.0.22");
        var resp = new MockHttpServletResponse();
        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getStatus()).isEqualTo(429);
    }

    // ─── Helper ───

    private MockHttpServletRequest post(String path) {
        return new MockHttpServletRequest("POST", path);
    }
}
