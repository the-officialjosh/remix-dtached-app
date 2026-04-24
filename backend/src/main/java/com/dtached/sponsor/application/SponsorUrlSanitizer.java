package com.dtached.sponsor.application;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;

/**
 * Pure URL sanitizer for sponsor {@code website_url} values. Rejects anything
 * that isn't a syntactically valid {@code http}/{@code https} URL with a real
 * host — including {@code javascript:}, {@code data:}, {@code file:},
 * {@code mailto:}, {@code ftp:}, scheme-less relative URLs, and malformed
 * input.
 *
 * <p>Used by the public click-tracking redirect in
 * {@link com.dtached.sponsor.application.service.SponsorClickService} so that
 * the browser only ever follows a safe navigation target — the sponsor's
 * {@code website_url} is stored as free text, so we MUST gate every outbound
 * redirect here.
 */
public final class SponsorUrlSanitizer {

    private SponsorUrlSanitizer() {
        // utility
    }

    /**
     * Return the parsed {@link URI} iff {@code raw} is a syntactically valid
     * absolute HTTP or HTTPS URL with a non-blank host. Empty otherwise.
     */
    public static Optional<URI> safeHttpsOrHttp(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null) {
                return Optional.empty();
            }
            String normalized = scheme.toLowerCase(Locale.ROOT);
            if (!normalized.equals("http") && !normalized.equals("https")) {
                return Optional.empty();
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(uri);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
