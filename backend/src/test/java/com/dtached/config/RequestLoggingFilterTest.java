package com.dtached.config;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RequestLoggingFilterTest {

    private RequestLoggingFilter filter;
    private FilterChain          chain;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {
        filter = new RequestLoggingFilter();
        chain  = mock(FilterChain.class);

        Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        logger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        logger.detachAppender(logAppender);
    }

    // ─── shouldNotFilter ───

    @Test
    void nonApiPathsAreSkipped() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/health");
        var resp = new MockHttpServletResponse();

        filter.doFilter(req, resp, chain);

        // shouldNotFilter delegates the call directly to the chain without entering doFilterInternal
        verify(chain).doFilter(req, resp);
        assertThat(logAppender.list).isEmpty();
    }

    // ─── Logging: method + URI + status ───

    @Test
    void apiRequestIsLoggedWithMethodUriAndStatus() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        var resp = new MockHttpServletResponse();
        resp.setStatus(200);

        filter.doFilterInternal(req, resp, chain);

        assertThat(logAppender.list).hasSize(1);
        String msg = logAppender.list.get(0).getFormattedMessage();
        assertThat(msg).contains("GET");
        assertThat(msg).contains("/api/events");
        assertThat(msg).contains("200");
    }

    // ─── Logging: query string ───

    @Test
    void queryStringIsIncludedInLoggedUri() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        req.setQueryString("type=7v7");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        String msg = logAppender.list.get(0).getFormattedMessage();
        assertThat(msg).contains("/api/events?type=7v7");
    }

    // ─── Logging: duration ───

    @Test
    void durationIsLogged() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/teams");
        var resp = new MockHttpServletResponse();

        doAnswer(inv -> {
            Thread.sleep(5);
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilterInternal(req, resp, chain);

        String msg = logAppender.list.get(0).getFormattedMessage();
        // Format is "(Xms)" — assert the "ms" token is present
        assertThat(msg).contains("ms");
        // Parse the numeric value between "(" and "ms)"
        int parenOpen  = msg.indexOf('(');
        int msIndex    = msg.indexOf("ms)", parenOpen);
        long duration  = Long.parseLong(msg.substring(parenOpen + 1, msIndex));
        assertThat(duration).isGreaterThanOrEqualTo(0);
    }

    // ─── Client IP: X-Forwarded-For ───

    @Test
    void clientIpComesFromXForwardedForWhenPresent() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/players");
        req.addHeader(RequestLoggingFilter.HEADER_X_FORWARDED_FOR, "203.0.113.5, 10.0.0.1");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        String msg = logAppender.list.get(0).getFormattedMessage();
        assertThat(msg).contains("client=203.0.113.5");
    }

    @Test
    void clientIpFallsBackToRemoteAddrWhenNoForwardedForHeader() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/players");
        req.setRemoteAddr("198.51.100.2");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        String msg = logAppender.list.get(0).getFormattedMessage();
        assertThat(msg).contains("client=198.51.100.2");
    }

    // ─── Filter order ───

    @Test
    void filterOrderIsAfterApiVersionFilter() {
        assertThat(filter.getOrder()).isGreaterThan(new ApiVersionFilter().getOrder());
    }

    // ─── Resilience: log even on chain exception ───

    @Test
    void logIsEmittedEvenWhenChainThrows() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        var resp = new MockHttpServletResponse();

        doThrow(new RuntimeException("boom")).when(chain).doFilter(any(), any());

        try {
            filter.doFilterInternal(req, resp, chain);
        } catch (RuntimeException ignored) {
            // expected — the finally block should still have logged
        }

        assertThat(logAppender.list).hasSize(1);
        String msg = logAppender.list.get(0).getFormattedMessage();
        assertThat(msg).contains("GET");
        assertThat(msg).contains("/api/events");
    }
}
