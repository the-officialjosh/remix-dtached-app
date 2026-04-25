package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.application.service.SponsorClickService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Optional;

/**
 * Public click-tracking redirect for sponsor placements (#857, J.7).
 *
 * <p>{@code GET /api/public/sponsors/placements/{id}/click} increments the
 * placement's click counter (rate-limited per IP) and 302-redirects to the
 * sanitized sponsor website. Non-HTTP(S) schemes, missing placements,
 * missing URLs, and inactive sponsors collapse to 404 so the endpoint
 * doesn't leak which of those conditions was true.
 *
 * <p>Public GET is already covered by {@code /api/public/** permitAll} in
 * {@link com.dtached.config.SecurityConfig} — no security-config changes
 * required for this controller.
 *
 * <p>CSRF is not a concern here: the write is a rate-limited integer
 * counter, not a state-carrying mutation. Using GET keeps the wiring
 * plain-HTML (an {@code <a href>} to the endpoint, browser follows the
 * 302) with no client-side JS needed.
 */
@RestController
@RequestMapping("/api/public/sponsors")
@RequiredArgsConstructor
public class PublicSponsorClickController {

    private final SponsorClickService clickService;

    @GetMapping("/placements/{placementId}/click")
    public ResponseEntity<Void> click(@PathVariable Long placementId,
                                      HttpServletRequest request) {
        Optional<URI> target = clickService.recordClickAndResolve(
                placementId, resolveClientIp(request), request.getHeader("User-Agent"));
        return target
                .<ResponseEntity<Void>>map(uri -> ResponseEntity.status(302).location(uri).build())
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Resolve client IP from standard proxy headers before falling back to
     * {@code remoteAddr}. Stays permissive — this IP is used only as a
     * rate-limit key, never as a security identity.
     */
    private static String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return comma < 0 ? forwarded.trim() : forwarded.substring(0, comma).trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.trim();
        }
        return request.getRemoteAddr();
    }
}
