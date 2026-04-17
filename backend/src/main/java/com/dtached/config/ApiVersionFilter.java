package com.dtached.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Servlet filter that adds API versioning and request-tracing headers to all
 * {@code /api/**} responses.
 *
 * <ul>
 *   <li>{@code X-API-Version: 1} — current API version, bumped when a breaking /api/v2/ path is introduced.</li>
 *   <li>{@code X-Request-ID} — unique request identifier for log correlation. If the caller
 *       supplies the header it is echoed back; otherwise a fresh UUID is generated.</li>
 * </ul>
 *
 * The request ID is also written into the SLF4J MDC under the key {@code requestId} so that
 * every log line emitted during the request lifecycle carries the same trace token.
 */
@Component
@Slf4j
public class ApiVersionFilter extends OncePerRequestFilter implements Ordered {

    static final String HEADER_API_VERSION = "X-API-Version";
    static final String HEADER_REQUEST_ID  = "X-Request-ID";
    static final String MDC_REQUEST_ID_KEY = "requestId";
    static final String API_VERSION_VALUE  = "1";

    /** Run just after the rate-limit filter (HIGHEST_PRECEDENCE + 5) so the request ID
     *  is in MDC before any downstream filter logs. */
    private static final int FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String requestId = request.getHeader(HEADER_REQUEST_ID);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }

        MDC.put(MDC_REQUEST_ID_KEY, requestId);
        try {
            response.setHeader(HEADER_API_VERSION, API_VERSION_VALUE);
            response.setHeader(HEADER_REQUEST_ID, requestId);
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_REQUEST_ID_KEY);
        }
    }
}
