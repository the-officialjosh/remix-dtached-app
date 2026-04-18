package com.dtached.team.port;

/**
 * Read model exposed via {@link TeamQueryPort} for cross-domain callers that
 * need team metadata but must not depend on the JPA {@code Team} entity.
 *
 * <p>This record is intentionally narrow: only the fields the port's
 * callers actually read. Adding a field here has a cost — every new field
 * is another coupling point that any domain pulling the port becomes
 * responsible for. If a caller needs something that isn't here, reach for
 * a new port method before widening the record.</p>
 *
 * <p>Field notes:</p>
 * <ul>
 *     <li>{@code teamTag} — short unique handle; nullable because legacy teams may not have one</li>
 *     <li>{@code status} — lifecycle string ("PENDING" / "APPROVED" / etc.)</li>
 *     <li>{@code rosterLocked} — whether the roster is frozen for the season</li>
 * </ul>
 */
public record TeamSummary(
        Long id,
        String name,
        String teamTag,
        String city,
        String provinceState,
        String status,
        boolean rosterLocked) {
}
