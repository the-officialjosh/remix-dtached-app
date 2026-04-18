package com.dtached.registration.domain.value;

/**
 * Aggregate count of registrations for a single event, broken down by kind.
 *
 * @param teams       number of team registrations (any status)
 * @param individuals number of individual (solo player) registrations (any status)
 * @param total       {@code teams + individuals} — pre-computed convenience
 */
public record RegistrationCounts(long teams, long individuals, long total) {

    public static RegistrationCounts of(long teams, long individuals) {
        return new RegistrationCounts(teams, individuals, teams + individuals);
    }
}
