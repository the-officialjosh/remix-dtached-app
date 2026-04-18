package com.dtached.auth.application.facade;

import jakarta.servlet.http.HttpServletRequest;
import com.dtached.auth.domain.entity.User;

/**
 * Request-level metadata carried alongside every authentication attempt.
 *
 * <p>Collected once at the controller layer and threaded through the
 * {@link AuthenticationFacade} to downstream concerns (audit logging,
 * login-session tracking, lockout alert emails). Keeps cross-cutting data
 * out of the verification path.
 *
 * @param ipAddress     best-effort client IP (honours {@code X-Forwarded-For})
 * @param userAgent     raw {@code User-Agent} header (may be {@code null})
 * @param correlationId optional request/trace id for log correlation
 * @param locale        request locale for localised messages (may be {@code null})
 */
public record AuthContext(
        String ipAddress,
        String userAgent,
        String correlationId,
        String locale
) {
    public static AuthContext fromHttp(HttpServletRequest request) {
        if (request == null) {
            return new AuthContext(null, null, null, null);
        }
        return new AuthContext(
                extractIp(request),
                request.getHeader("User-Agent"),
                request.getHeader("X-Correlation-Id"),
                request.getHeader("Accept-Language")
        );
    }

    public static AuthContext empty() {
        return new AuthContext(null, null, null, null);
    }

    private static String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
