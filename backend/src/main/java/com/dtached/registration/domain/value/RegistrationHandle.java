package com.dtached.registration.domain.value;

import java.util.Objects;

/**
 * Opaque handle identifying a mutable registration (either a {@link RegistrationView.TeamView}
 * or {@link RegistrationView.IndividualView}). Used as the endpoint identifier so REST URLs
 * share one shape regardless of which underlying table a registration lives in.
 *
 * <p>{@link RegistrationView.Kind#TEAM_ASSIGNED} is intentionally rejected — those views
 * are read-only projections owned by a coach; they have no mutable handle of their own.
 *
 * <p>Token format: {@code "TEAM:17"} or {@code "INDIVIDUAL:42"}. Suitable for URL path segments.
 */
public record RegistrationHandle(RegistrationView.Kind kind, Long id) {

    public RegistrationHandle {
        Objects.requireNonNull(kind, "kind cannot be null");
        Objects.requireNonNull(id, "id cannot be null");
        if (kind == RegistrationView.Kind.TEAM_ASSIGNED) {
            throw new IllegalArgumentException(
                    "TEAM_ASSIGNED is a read-only projection; no handle exists for it");
        }
    }

    public static RegistrationHandle team(Long id) {
        return new RegistrationHandle(RegistrationView.Kind.TEAM, id);
    }

    public static RegistrationHandle individual(Long id) {
        return new RegistrationHandle(RegistrationView.Kind.INDIVIDUAL, id);
    }

    /**
     * Serialize as a URL-safe token (e.g. {@code "TEAM:17"}).
     */
    public String toToken() {
        return kind.name() + ":" + id;
    }

    /**
     * Parse a token produced by {@link #toToken()}.
     *
     * @throws IllegalArgumentException if the token is malformed or references a
     *                                  non-mutable kind (e.g. TEAM_ASSIGNED)
     */
    public static RegistrationHandle parse(String token) {
        if (token == null) {
            throw new IllegalArgumentException("Registration handle token cannot be null");
        }
        int sep = token.indexOf(':');
        if (sep <= 0 || sep == token.length() - 1) {
            throw new IllegalArgumentException("Invalid registration handle: " + token);
        }
        String kindPart = token.substring(0, sep);
        String idPart = token.substring(sep + 1);

        RegistrationView.Kind kind;
        try {
            kind = RegistrationView.Kind.valueOf(kindPart);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown registration kind: " + kindPart);
        }

        long id;
        try {
            id = Long.parseLong(idPart);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Registration id is not a number: " + idPart);
        }

        return new RegistrationHandle(kind, id);
    }
}
