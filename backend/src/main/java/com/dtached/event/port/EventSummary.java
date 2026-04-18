package com.dtached.event.port;

import java.time.LocalDate;

/**
 * Read model exposed via {@link EventQueryPort} for cross-domain callers
 * that need event metadata but must not depend on the JPA
 * {@code TournamentEvent} entity.
 *
 * <p>Intentionally narrow: only the fields the port's callers actually
 * read. If a caller needs something else, reach for a new port method
 * before widening the record.</p>
 */
public record EventSummary(
        Long id,
        String name,
        String status,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate registrationDeadline,
        String bannerUrl
) {
}
