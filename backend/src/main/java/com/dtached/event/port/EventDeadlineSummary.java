package com.dtached.event.port;

import java.time.LocalDate;

/**
 * Narrow projection used by {@code RecipientResolverService} to
 * dispatch "deadline soon" reminders — only the id, name and deadline
 * are needed to build the recipient map.
 */
public record EventDeadlineSummary(
        Long id,
        String name,
        LocalDate registrationDeadline
) {
}
