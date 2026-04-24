package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.application.ClickRateLimiter;
import com.dtached.sponsor.application.SponsorUrlSanitizer;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.infrastructure.repository.SponsorPlacementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.Optional;

/**
 * Public click-tracking service for sponsor placements. Resolves a placement
 * id to a safe outbound {@link URI} while debouncing repeat counts from the
 * same IP via {@link ClickRateLimiter}.
 *
 * <p>Every failure mode collapses to {@link Optional#empty()} so the
 * controller can uniformly return 404 without leaking whether the placement
 * exists, whether the sponsor is active, or whether the URL was unsafe.
 *
 * <p>Counter increments use {@link SponsorPlacementRepository#incrementClickCount}
 * — a single-statement UPDATE — to avoid the lost-update race that a
 * select-then-save pattern would introduce under concurrent clicks.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class SponsorClickService {

    private static final String AUDIT_TYPE = "SPONSOR_CLICK";

    private final SponsorPlacementRepository placementRepository;
    private final ClickRateLimiter rateLimiter;
    private final AuditService auditService;

    /**
     * Resolve a click into a safe redirect target. Returns empty when the
     * placement is missing, soft-deleted (via {@code @SQLRestriction}), the
     * sponsor is inactive, the stored URL is blank, or the URL fails
     * sanitization. The rate limiter gates whether the click counter is
     * incremented — the caller still gets their redirect either way.
     */
    public Optional<URI> recordClickAndResolve(Long placementId, String clientIp) {
        Optional<SponsorPlacement> placementOpt = placementRepository.findById(placementId);
        if (placementOpt.isEmpty()) {
            return Optional.empty();
        }
        SponsorPlacement placement = placementOpt.get();
        Sponsor sponsor = placement.getSponsor();
        if (sponsor == null || Boolean.FALSE.equals(sponsor.getIsActive())) {
            return Optional.empty();
        }

        Optional<URI> sanitized = SponsorUrlSanitizer.safeHttpsOrHttp(sponsor.getWebsiteUrl());
        if (sanitized.isEmpty()) {
            return Optional.empty();
        }

        if (rateLimiter.shouldCount(clientIp, placementId)) {
            placementRepository.incrementClickCount(placementId);
            logSafely(placementId, "CLICK",
                    "Sponsor click counted: placement=" + placementId
                            + ", ipPrefix=" + truncateIp(clientIp));
        }

        return sanitized;
    }

    /**
     * Truncate the IP for audit logging. IPv4: drop the last octet. IPv6:
     * keep the first 4 groups. Conservative — keeps enough for pattern
     * analysis without storing a full PII-grade identifier in the audit log.
     */
    private static String truncateIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return "unknown";
        }
        if (ip.contains(":")) {
            String[] parts = ip.split(":");
            int keep = Math.min(4, parts.length);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < keep; i++) {
                if (i > 0) sb.append(":");
                sb.append(parts[i]);
            }
            sb.append("::/64");
            return sb.toString();
        }
        int lastDot = ip.lastIndexOf('.');
        if (lastDot < 0) {
            return ip;
        }
        return ip.substring(0, lastDot) + ".0/24";
    }

    /**
     * Audit is observability only — never let a failure here roll back the
     * caller's transaction. Mirrors the pattern in {@code SponsorService} /
     * {@code SponsorPlacementService}.
     */
    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write sponsor-click audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
