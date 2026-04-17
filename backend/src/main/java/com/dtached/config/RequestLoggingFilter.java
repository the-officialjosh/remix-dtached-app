package com.dtached.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Servlet filter that logs one structured line per {@code /api/**} request on completion.
 *
 * <p>Each log line contains the HTTP method, full request URI (including query string),
 * response status code, elapsed time in milliseconds, and the originating client IP.
 * The MDC {@code requestId} key populated by {@link ApiVersionFilter} is automatically
 * prepended to the line by the SLF4J logging pattern, so no explicit correlation-ID
 * extraction is required here.</p>
 *
 * <p><b>Filter order:</b> {@code HIGHEST_PRECEDENCE + 20} — intentionally runs <em>after</em>
 * {@link ApiVersionFilter} ({@code HIGHEST_PRECEDENCE + 10}) so that the MDC {@code requestId}
 * is already set by the time this filter emits its log line.</p>
 *
 * <p>Non-{@code /api/} paths (health checks, actuator, static assets) are skipped via
 * {@link #shouldNotFilter} to avoid noise.</p>
 */
@Component
@Slf4j
public class RequestLoggingFilter extends OncePerRequestFilter implements Ordered {

    static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    static final int    FILTER_ORDER            = Ordered.HIGHEST_PRECEDENCE + 20;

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

        long start = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            log.info("{} {} -> {} ({}ms) client={}",
                    request.getMethod(),
                    buildUri(request),
                    response.getStatus(),
                    System.currentTimeMillis() - start,
                    resolveClientIp(request));
        }
    }

    private static String buildUri(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String qs  = request.getQueryString();
        return qs != null ? uri + "?" + qs : uri;
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader(HEADER_X_FORWARDED_FOR);
        if (xff != null && !xff.isBlank()) {
            // XFF may be a comma-separated chain; the leftmost token is the original client
            int comma = xff.indexOf(',');
            return comma >= 0 ? xff.substring(0, comma).trim() : xff.trim();
        }
        return request.getRemoteAddr();
    }
}
