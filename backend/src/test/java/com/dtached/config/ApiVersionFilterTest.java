package com.dtached.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ApiVersionFilterTest {

    private ApiVersionFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new ApiVersionFilter();
        chain  = mock(FilterChain.class);
    }

    // ─── shouldNotFilter ───

    @Test
    void nonApiPathsAreSkipped() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/health");
        var resp = new MockHttpServletResponse();

        filter.doFilter(req, resp, chain);

        assertThat(resp.getHeader(ApiVersionFilter.HEADER_API_VERSION)).isNull();
        assertThat(resp.getHeader(ApiVersionFilter.HEADER_REQUEST_ID)).isNull();
        verify(chain).doFilter(req, resp);
    }

    // ─── X-API-Version ───

    @Test
    void apiVersionHeaderIsAddedToApiRequests() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getHeader(ApiVersionFilter.HEADER_API_VERSION))
                .isEqualTo(ApiVersionFilter.API_VERSION_VALUE);
        verify(chain).doFilter(req, resp);
    }

    // ─── X-Request-ID — generated ───

    @Test
    void requestIdIsGeneratedWhenAbsent() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        String requestId = resp.getHeader(ApiVersionFilter.HEADER_REQUEST_ID);
        assertThat(requestId).isNotNull().isNotBlank();
        // Should be a valid UUID
        assertThat(requestId).matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    @Test
    void eachRequestGetsDifferentGeneratedRequestId() throws Exception {
        var req1  = new MockHttpServletRequest("GET", "/api/events");
        var resp1 = new MockHttpServletResponse();
        var req2  = new MockHttpServletRequest("GET", "/api/events");
        var resp2 = new MockHttpServletResponse();

        filter.doFilterInternal(req1, resp1, chain);
        filter.doFilterInternal(req2, resp2, chain);

        assertThat(resp1.getHeader(ApiVersionFilter.HEADER_REQUEST_ID))
                .isNotEqualTo(resp2.getHeader(ApiVersionFilter.HEADER_REQUEST_ID));
    }

    // ─── X-Request-ID — pass-through ───

    @Test
    void existingRequestIdIsEchoedBack() throws Exception {
        String clientId = "client-provided-id-abc123";
        var req  = new MockHttpServletRequest("GET", "/api/events");
        req.addHeader(ApiVersionFilter.HEADER_REQUEST_ID, clientId);
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        assertThat(resp.getHeader(ApiVersionFilter.HEADER_REQUEST_ID)).isEqualTo(clientId);
    }

    @Test
    void blankRequestIdIsReplacedWithGenerated() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/events");
        req.addHeader(ApiVersionFilter.HEADER_REQUEST_ID, "   ");
        var resp = new MockHttpServletResponse();

        filter.doFilterInternal(req, resp, chain);

        String requestId = resp.getHeader(ApiVersionFilter.HEADER_REQUEST_ID);
        assertThat(requestId).isNotBlank();
        assertThat(requestId).doesNotContain(" ");
    }

    // ─── MDC ───

    @Test
    void requestIdIsPlacedInMdcDuringFilterExecution() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/teams");
        var resp = new MockHttpServletResponse();

        // Capture MDC value from inside the chain
        var capturedMdc = new String[1];
        doAnswer(inv -> {
            capturedMdc[0] = MDC.get(ApiVersionFilter.MDC_REQUEST_ID_KEY);
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilterInternal(req, resp, chain);

        assertThat(capturedMdc[0]).isNotNull().isNotBlank();
    }

    @Test
    void mdcIsRemovedAfterFilterCompletes() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/teams");
        var resp = new MockHttpServletResponse();

        MDC.remove(ApiVersionFilter.MDC_REQUEST_ID_KEY); // ensure clean state
        filter.doFilterInternal(req, resp, chain);

        assertThat(MDC.get(ApiVersionFilter.MDC_REQUEST_ID_KEY)).isNull();
    }

    @Test
    void mdcIsRemovedEvenWhenChainThrows() throws Exception {
        var req  = new MockHttpServletRequest("GET", "/api/teams");
        var resp = new MockHttpServletResponse();

        doThrow(new RuntimeException("downstream error")).when(chain).doFilter(any(), any());

        try {
            filter.doFilterInternal(req, resp, chain);
        } catch (RuntimeException ignored) {
            // expected
        }

        assertThat(MDC.get(ApiVersionFilter.MDC_REQUEST_ID_KEY)).isNull();
    }

    @Test
    void clientRequestIdIsUsedInMdc() throws Exception {
        String clientId = "trace-abc-456";
        var req  = new MockHttpServletRequest("GET", "/api/teams");
        req.addHeader(ApiVersionFilter.HEADER_REQUEST_ID, clientId);
        var resp = new MockHttpServletResponse();

        var capturedMdc = new String[1];
        doAnswer(inv -> {
            capturedMdc[0] = MDC.get(ApiVersionFilter.MDC_REQUEST_ID_KEY);
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilterInternal(req, resp, chain);

        assertThat(capturedMdc[0]).isEqualTo(clientId);
    }

    // ─── Filter order ───

    @Test
    void filterOrderIsGreaterThanRateLimitFilter() {
        // RateLimitFilter is HIGHEST_PRECEDENCE + 5; ApiVersionFilter should run after
        assertThat(filter.getOrder()).isGreaterThan(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 5);
    }
}
